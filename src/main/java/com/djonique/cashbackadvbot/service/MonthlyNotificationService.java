package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.bot.BotSender;
import com.djonique.cashbackadvbot.bot.SendOutcome;
import com.djonique.cashbackadvbot.bot.keyboard.KeyboardFactory;
import com.djonique.cashbackadvbot.domain.AppUser;
import com.djonique.cashbackadvbot.repository.AppUserRepository;
import com.djonique.cashbackadvbot.repository.UserBankSelectionRepository;
import com.djonique.cashbackadvbot.util.LogUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

/*
 * Ежемесячный цикл: напоминание «выберите категории» и очистка старых выборов.
 *
 * Оба сценария запускаются планировщиком, но решают разные задачи:
 *
 * - #processNewMonth() — доставка напоминаний по часовым зонам
 *       с защитой от повторов и catch-up после простоя;
 * - #deleteOldSelections() — housekeeping, чтобы таблица выборов
 *       не росла бесконечно.
 *
 * Месяц и время здесь всегда считаются через Clock и зону пользователя,
 * а не через системное время JVM.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MonthlyNotificationService {

    private static final String NOTIFICATION_TEXT = "Выберите категории кешбэка на %s";
    // Напоминание уходит в 00:05 по зоне пользователя, а не по Москве.
    private static final LocalTime NOTIFY_AFTER = LocalTime.of(0, 5);
    private static final int PAGE_SIZE = 500;
    private static final long RATE_LIMIT_DELAY_MS = 50L;

    private final AppUserRepository appUserRepository;
    private final UserBankSelectionRepository userBankSelectionRepository;
    private final BotSender botSender;
    private final UserStateService userStateService;
    private final KeyboardFactory keyboardFactory;
    private final TimeZoneService timeZoneService;
    private final Clock clock;

    /*
     * Очистка старых выборов: housekeeping, точность до часа не нужна.
     * Порог берём по Москве с запасом в один месяц, потому что вокруг
     * границы месяца запись может легально попасть в предыдущий месяц
     * (разброс зон РФ — 11 часов). Так свежие данные удалить невозможно.
     */
    @Scheduled(cron = "0 20 0 1 * *", zone = "Europe/Moscow")
    @Transactional
    public void deleteOldSelections() {
        String keepFrom = YearMonth.now(clock.withZone(TimeZoneService.FALLBACK_ZONE))
                .minusMonths(1)
                .toString();
        userBankSelectionRepository.deleteOldSelections(keepFrom);
        log.info("Удалены выборы старше месяца: оставлены с {}", keepFrom);
    }

    /*
     * Тик каждые 5 минут вместо одного запуска в московскую полночь:
     * у Владивостока 1-е число наступает на 7 часов раньше, у Калининграда —
     * на час позже. Условие «>= 00:05» вместо точного окна даёт бесплатный
     * catch-up: если приложение лежало в 00:05, оно дошлёт при следующем тике.
     */
    @Scheduled(cron = "0 */5 * * * *")
    public void processNewMonth() {
        try {
            broadcastDueZones();
        } catch (RuntimeException e) {
            log.error("Новый месяц: рассылка прервана: {}", LogUtils.sanitize(e));
        }
    }

    /*
     * Обходим только зоны, в которых есть пользователи. Обычно это одна-две
     * зоны, поэтому лишних запросов нет; если появится зона вне справочника,
     * она тоже получит напоминание.
     */
    void broadcastDueZones() {
        for (String iana : timeZoneService.activeZoneIds()) {
            ZoneId zone = timeZoneService.resolve(iana);
            if (LocalTime.now(clock.withZone(zone)).isBefore(NOTIFY_AFTER)) {
                continue;
            }
            String month = timeZoneService.currentMonth(zone);
            broadcastZone(iana, month);
        }
    }

    /*
     * Keyset-пагинация по id: курсор не зависит от смещения, поэтому
     * перезапуск после падения продолжает с последнего обработанного
     * пользователя и не дублирует уже отправленные уведомления.
     */
    void broadcastZone(String zone, String month) {
        String monthName = timeZoneService.monthName(month);

        long lastId = 0L;
        int sent = 0;
        while (true) {
            List<AppUser> users = appUserRepository.findUsersToNotify(
                    zone, month, lastId, PageRequest.of(0, PAGE_SIZE));
            if (users.isEmpty()) {
                break;
            }

            List<Long> userIds = users.stream().map(AppUser::getId).toList();
            userStateService.clearStates(userIds);

            for (AppUser user : users) {
                /*
                 * Ошибка одного получателя (например, пользователь заблокировал
                 * бота) не должна обрывать рассылку остальным.
                 */
                try {
                    SendOutcome outcome = sendNotification(user, monthName);
                    if (outcome == SendOutcome.SENT) {
                        markNotified(user, month);
                        sent++;
                    } else if (outcome == SendOutcome.BLOCKED) {
                        markBlocked(user);
                    }
                } catch (RuntimeException e) {
                    log.error("Новый месяц: ошибка рассылки userId={}, chatId={}: {}",
                            user.getId(),
                            LogUtils.maskChatId(user.getTelegramChatId()),
                            LogUtils.sanitize(e));
                }

                if (!sleepBetweenMessages()) {
                    log.warn("Новый месяц: рассылка прервана, zone={}, lastId={}",
                            zone, user.getId());
                    return;
                }
            }

            lastId = users.getLast().getId();
            log.info("Новый месяц: zone={}, month={}, lastId={}, отправлено={}",
                    zone, month, lastId, sent);
        }
        log.info("Новый месяц: zone={}, month={}, рассылка завершена, отправлено={}",
                zone, month, sent);
    }

    /*
     * Отправляет одно напоминание и возвращает результат доставки.
     *
     * SendOutcome нужен, чтобы вызывающий код различал три исхода:
     * отправлено (можно ставить отметку), пользователь заблокировал бота
     * (нужно пометить и больше не пытаться) и временная ошибка (ничего не меняем,
     * следующая рассылка попробует снова).
     */
    private SendOutcome sendNotification(AppUser user, String monthName) {
        SendOutcome outcome = botSender.sendOutcome(
                user.getTelegramChatId(),
                String.format(NOTIFICATION_TEXT, monthName),
                keyboardFactory.getMonthlyNotificationKeyboard());
        if (outcome == SendOutcome.SENT) {
            log.info("Напоминание отправлено: userId={}", user.getId());
        }
        return outcome;
    }

    /*
     * Отметку ставим только после успешной отправки. Каждый UPDATE — отдельная
     * короткая транзакция, поэтому многотысячная рассылка не держит
     * одну транзакцию часами.
     */
    private void markNotified(AppUser user, String month) {
        appUserRepository.markNotified(user.getId(), month);
    }

    /*
     * 403 от Telegram: пользователь заблокировал бота. Выбор пользователя
     * не трогаем, просто перестаём его выбирать до следующего обращения.
     */
    private void markBlocked(AppUser user) {
        appUserRepository.markBlocked(user.getId(), clock.instant());
        log.info("Пользователь заблокировал бота: userId={}", user.getId());
    }

    /*
     * Небольшая пауза между сообщениями, чтобы не упереться в лимиты Telegram.
     *
     * Возвращает false, если поток прервали (приложение останавливается):
     * тогда рассылка аккуратно прекращается, а last_id не сдвигается —
     * следующий запуск продолжит с того же пользователя. Флаг прерывания
     * восстанавливаем, чтобы остановку увидели и выше по стеку.
     */
    private boolean sleepBetweenMessages() {
        try {
            Thread.sleep(RATE_LIMIT_DELAY_MS);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
