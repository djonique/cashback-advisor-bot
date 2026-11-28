package com.djonique.cashbackadvbot.bot.handler;

import com.djonique.cashbackadvbot.bot.BotSender;
import com.djonique.cashbackadvbot.bot.keyboard.KeyboardFactory;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.service.TimeZoneService;
import com.djonique.cashbackadvbot.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.objects.Message;

/*
 * Приём данных из Mini App. Страница присылает строку "tz:<IANA>",
 * Telegram доставляет её как message.web_app_data.
 *
 * Mini App не заменяет кнопки городов, а дополняет их: если клиент не
 * поддерживает web_app или зона определилась неверно, пользователь
 * выбирает город вручную.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MiniAppHandler {

    public static final String ZONE_DATA_PREFIX = "tz:";

    private static final String INVALID_ZONE_TEXT = """
            Не удалось определить часовой пояс.
            Выберите город кнопкой ниже — напоминание придёт по нему.""";
    private static final String ZONE_SAVED_TEXT = """
            ✅ Часовой пояс сохранён: %s.

            %s""";
    private static final String REMINDER_ENABLED_TEXT =
            "Напоминание о настройке кешбэка придёт 1-го числа в 00:05 по вашему времени.";
    private static final String REMINDER_DISABLED_TEXT =
            "Напоминания отключены — включить их можно в разделе «⚙️ Настроить кешбэк».";

    private final UserService userService;
    private final TimeZoneService timeZoneService;
    private final KeyboardFactory keyboardFactory;
    private final BotSender botSender;

    public void handleWebAppData(Message message) {
        if (message.getWebAppData() == null) {
            return;
        }
        Long chatId = message.getChatId();
        // upsert заодно снимает отметку «бот заблокирован».
        UserRef user = userService.findOrCreate(chatId, username(message));

        String zone = extractZone(message.getWebAppData().getData());
        if (zone == null) {
            log.warn("Mini App прислал некорректную зону: userId={}", user.id());
            botSender.send(chatId, INVALID_ZONE_TEXT,
                    keyboardFactory.getTimeZoneKeyboard(
                            timeZoneService.options(),
                            timeZoneService.resolve(user.timeZone()).getId()));
            return;
        }

        timeZoneService.setZone(user.id(), zone);
        log.info("Часовой пояс из Mini App сохранён: userId={}, zone={}", user.id(), zone);
        // Зона и флаг напоминаний уже есть в UserRef — лишних SELECT в app_user нет.
        String reminder = user.notificationsEnabled()
                ? REMINDER_ENABLED_TEXT
                : REMINDER_DISABLED_TEXT;
        botSender.send(chatId,
                ZONE_SAVED_TEXT.formatted(timeZoneService.zoneLabel(zone), reminder),
                keyboardFactory.getZoneSavedKeyboard());
    }

    /*
     * Префикс отделяет данные Mini App от возможных будущих сценариев.
     * Строку без префикса тоже принимаем: так проще тестировать и не
     * ломаться, если страницу обновят раньше бота.
     */
    private String extractZone(String data) {
        if (data == null) {
            return null;
        }
        String value = data.trim();
        if (value.startsWith(ZONE_DATA_PREFIX)) {
            value = value.substring(ZONE_DATA_PREFIX.length()).trim();
        }
        return TimeZoneService.isValid(value) ? value : null;
    }

    private String username(Message message) {
        return message.getFrom() != null ? message.getFrom().getUserName() : null;
    }
}
