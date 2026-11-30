package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.domain.AppUser;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.exception.ValidationException;
import com.djonique.cashbackadvbot.repository.AppUserRepository;
import com.djonique.cashbackadvbot.util.LogUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Жизненный цикл пользователя бота: регистрация при первом контакте и настройки.
 *
 * Главное здесь — не «создать строку», а сделать это безопасно при повторной
 * доставке update от Telegram. Поэтому регистрация идёт через атомарный upsert,
 * а не через find + save.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final AppUserRepository appUserRepository;
    private final TimeZoneService timeZoneService;

    /*
     * Находит пользователя или создаёт его одним атомарным SQL-запросом.
     * Перехват DataIntegrityViolationException здесь недопустим: ошибка
     * constraint'а помечает текущую транзакцию rollback-only, и вызывающий
     * код (например, processPayment) падает на commit.
     *
     * Upsert заодно снимает telegram_blocked_at: любое обращение пользователя
     * означает, что бот больше не заблокирован.
     *
     * Возвращаем UserRef, а не сущность: дальше по коду (хендлеры, клавиатуры)
     * JPA-прокси не нужны, а снимок безопасно использовать вне транзакции.
     *
     * Параметр telegramChatId: чат из update
     * Параметр username: имя из Telegram; может быть null и не перетирает старое
     * Возвращает: актуальный снимок пользователя
     */
    @Transactional
    public UserRef findOrCreate(Long telegramChatId, String username) {
        AppUser user = appUserRepository.upsert(telegramChatId, username);
        log.debug("Пользователь найден или создан: id={}, chatId={}",
                user.getId(), LogUtils.maskChatId(telegramChatId));
        return new UserRef(user.getId(), user.getTelegramChatId(),
                user.getTimezone(), user.isNotificationsEnabled());
    }

    /*
     * Переключает ежемесячные напоминания и возвращает новое состояние.
     *
     * При включении «догоняем» текущий месяц: без этого первый же тик
     * планировщика прислал бы напоминание за месяц, в котором пользователь
     * был отписан. Следующее напоминание придёт 1-го числа в 00:05 по его зоне.
     *
     * Флаг касается только напоминаний: ответы на сообщения и платежи работают
     * независимо от него.
     *
     * Параметр userId: id пользователя
     * Возвращает: новое состояние флага: true — напоминания включены
     */
    @Transactional
    public boolean toggleNotifications(Long userId) {
        AppUser user = requireUser(userId);
        boolean enabled = !user.isNotificationsEnabled();
        user.setNotificationsEnabled(enabled);
        if (enabled) {
            user.setLastNotifiedMonth(timeZoneService.currentMonth(userId));
        }
        log.info("Напоминания переключены: userId={}, enabled={}", userId, enabled);
        return enabled;
    }

    /*
     * Загружает пользователя или бросает понятную ошибку.
     *
     * Зачем отдельный метод: id приходит из callback-данных, которые пользователь
     * теоретически может подделать. «Пользователь не найден» — это validation-ошибка,
     * а не 500, и сообщение можно показать в чате.
     */
    private AppUser requireUser(Long userId) {
        return appUserRepository.findById(userId)
                .orElseThrow(() -> new ValidationException("Пользователь не найден"));
    }
}
