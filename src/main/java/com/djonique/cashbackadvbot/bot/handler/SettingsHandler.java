package com.djonique.cashbackadvbot.bot.handler;

import com.djonique.cashbackadvbot.bot.BotMessages;
import com.djonique.cashbackadvbot.bot.BotSender;
import com.djonique.cashbackadvbot.bot.CallbackData;
import com.djonique.cashbackadvbot.bot.keyboard.KeyboardFactory;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.exception.ValidationException;
import com.djonique.cashbackadvbot.service.TimeZoneService;
import com.djonique.cashbackadvbot.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;

/*
 * Настройки внутри мастера «Настроить кешбэк»: напоминания и часовой пояс.
 * Вынесено из SetupHandler, чтобы мастер категорий не разрастался.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SettingsHandler {

    private static final String ZONE_TITLE = """
            🌍 Выберите ваш часовой пояс.

            По нему определяется, когда наступает новый месяц и когда придёт
            напоминание: 1-го числа в 00:05 по вашему времени.""";
    private static final String MINI_APP_HINT_TEXT = """
            📍 Нажмите кнопку «Определить автоматически» под полем ввода.

            Страница возьмёт часовой пояс из настроек телефона и пришлёт его боту —
            вводить ничего не нужно.""";

    private final UserService userService;
    private final TimeZoneService timeZoneService;
    private final KeyboardFactory keyboardFactory;
    private final BotSender botSender;
    private final CallbackSupport callbackSupport;
    private final SetupHandler setupHandler;

    public void toggleNotifications(CallbackQuery callbackQuery, UserRef user) {
        if (user == null) {
            botSender.answerCallback(callbackQuery.getId(), BotMessages.USER_NOT_FOUND);
            return;
        }

        boolean enabled = userService.toggleNotifications(user.id());
        if (!setupHandler.renderSetupScreen(callbackQuery, user.withNotifications(enabled))) {
            botSender.answerCallback(callbackQuery.getId(), BotMessages.MENU_UPDATE_FAILED);
            return;
        }
        botSender.answerCallback(callbackQuery.getId(), enabled
                ? "🔔 Напоминания включены"
                : "🔕 Напоминания отключены");
    }

    public void showTimeZones(CallbackQuery callbackQuery, UserRef user) {
        if (user == null) {
            botSender.answerCallback(callbackQuery.getId(), BotMessages.USER_NOT_FOUND);
            return;
        }

        String currentZone = timeZoneService.resolve(user.timeZone()).getId();
        if (!callbackSupport.editOrSend(callbackQuery, ZONE_TITLE,
                keyboardFactory.getTimeZoneKeyboard(timeZoneService.options(), currentZone))) {
            botSender.answerCallback(callbackQuery.getId(), BotMessages.MENU_UPDATE_FAILED);
            return;
        }
        botSender.answerCallback(callbackQuery.getId(), null);
    }

    /*
     * Mini App открывается только кнопкой reply-клавиатуры: для inline-кнопки
     * Telegram не доставляет web_app_data, и сохранённая вручную зона
     * оставалась бы прежней. Поэтому сначала отправляем отдельное сообщение
     * с такой кнопкой, а не открываем страницу прямо из inline-клавиатуры.
     */
    public void showMiniAppButton(CallbackQuery callbackQuery, UserRef user) {
        if (user == null) {
            botSender.answerCallback(callbackQuery.getId(), BotMessages.USER_NOT_FOUND);
            return;
        }

        ReplyKeyboardMarkup keyboard = keyboardFactory.getMiniAppReplyKeyboard();
        Long chatId = callbackSupport.getChatId(callbackQuery);
        if (keyboard == null || chatId == null) {
            botSender.answerCallback(callbackQuery.getId(), BotMessages.MENU_UPDATE_FAILED);
            return;
        }

        botSender.answerCallback(callbackQuery.getId(), null);
        botSender.send(chatId, MINI_APP_HINT_TEXT, keyboard);
    }

    public void selectTimeZone(String data, CallbackQuery callbackQuery, UserRef user) {
        if (user == null) {
            botSender.answerCallback(callbackQuery.getId(), BotMessages.USER_NOT_FOUND);
            return;
        }

        String iana = data.substring(CallbackData.ZONE_SET_PREFIX.length());
        try {
            timeZoneService.setZone(user.id(), iana);
        } catch (ValidationException e) {
            log.warn("Некорректный часовой пояс в callback: userId={}, zone={}", user.id(), iana);
            botSender.answerCallback(callbackQuery.getId(), e.getMessage());
            return;
        }

        if (!setupHandler.renderSetupScreen(callbackQuery, user.withTimeZone(iana))) {
            botSender.answerCallback(callbackQuery.getId(), BotMessages.MENU_UPDATE_FAILED);
            return;
        }
        botSender.answerCallback(callbackQuery.getId(),
                "🌍 Часовой пояс: " + timeZoneService.zoneLabel(iana));
    }
}
