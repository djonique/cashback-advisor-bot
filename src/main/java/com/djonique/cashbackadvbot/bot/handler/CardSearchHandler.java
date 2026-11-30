package com.djonique.cashbackadvbot.bot.handler;

import com.djonique.cashbackadvbot.bot.BotMessages;
import com.djonique.cashbackadvbot.bot.BotSender;
import com.djonique.cashbackadvbot.bot.keyboard.KeyboardFactory;
import com.djonique.cashbackadvbot.bot.state.DialogState;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.service.UserStateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;

/*
 * Меню поиска карты: выбор способа (магазин, категория, MCC) и подготовка ввода.
 *
 * Сам поиск выполняет CardHandler, когда пользователь пришлёт текст.
 * Здесь только навигация и перевод FSM в AWAITING_CARD_QUERY, чтобы
 * следующее сообщение было понято как запрос, а не как команда.
 */
@Component
@RequiredArgsConstructor
public class CardSearchHandler {

    private static final String CHOOSE_SEARCH_TEXT = "Выберите способ поиска:";

    private static final String ENTER_STORE_TEXT =
            "Введите название магазина (например, Пятёрочка):";
    private static final String ENTER_CATEGORY_TEXT =
            "Введите название категории (например, Супермаркеты):";
    private static final String ENTER_MCC_TEXT =
            "Введите 4-значный MCC-код (например, 5411):";

    private final CallbackSupport callbackSupport;
    private final UserStateService userStateService;
    private final KeyboardFactory keyboardFactory;
    private final BotSender botSender;

    /*
     * Показывает меню поиска после нажатия «Подобрать карту».
     *
     * Состояние сбрасывается: если пользователь начал мастер настройки и передумал,
     * поиск не должен остаться «внутри» мастера. Проверка ensureState
     * отсекает нажатие, если сейчас идёт ввод процента или суммы доната.
     */
    public void handleChoose(CallbackQuery callbackQuery, UserRef user) {
        if (callbackSupport.ensureState(user, callbackQuery, DialogState.IDLE)) {
            return;
        }
        userStateService.clearState(user.id());
        showSearchMenu(callbackQuery);
    }

    /*
     * Возвращает в меню способов поиска (кнопка «Назад»).
     *
     * Здесь пользователь может быть null: callback мог прийти из старого
     * сообщения, когда пользователя ещё не было в БД. Отвечаем понятной ошибкой,
     * а не пытаемся работать с null.
     */
    public void handleMenu(CallbackQuery callbackQuery, UserRef user) {
        if (user == null) {
            botSender.answerCallback(callbackQuery.getId(), BotMessages.USER_NOT_FOUND);
            return;
        }
        userStateService.clearState(user.id());
        showSearchMenu(callbackQuery);
    }

    // Переводит диалог в ожидание названия магазина.
    public void handleCardByStore(CallbackQuery callbackQuery, UserRef user) {
        openInput(callbackQuery, user, ENTER_STORE_TEXT);
    }

    // Переводит диалог в ожидание названия категории кешбэка.
    public void handleCardByCategory(CallbackQuery callbackQuery, UserRef user) {
        openInput(callbackQuery, user, ENTER_CATEGORY_TEXT);
    }

    // Переводит диалог в ожидание четырёхзначного MCC-кода.
    public void handleCardByMcc(CallbackQuery callbackQuery, UserRef user) {
        openInput(callbackQuery, user, ENTER_MCC_TEXT);
    }

    /*
     * Общий шаг для всех трёх способов поиска.
     *
     * Отличается только подсказка; состояние и клавиатура одинаковые. Состояние
     * AWAITING_CARD_QUERY разрешено как текущее, потому что пользователь
     * может переключить способ поиска, не выходя из него.
     */
    private void openInput(CallbackQuery callbackQuery, UserRef user, String text) {
        if (callbackSupport.ensureState(user, callbackQuery,
                DialogState.IDLE,
                DialogState.AWAITING_CARD_QUERY)) {
            return;
        }
        userStateService.setState(user.id(), DialogState.AWAITING_CARD_QUERY, null);
        if (!callbackSupport.editOrSend(callbackQuery, text,
                keyboardFactory.getBackToCardMenuKeyboard())) {
            botSender.answerCallback(callbackQuery.getId(), BotMessages.MENU_UPDATE_FAILED);
            return;
        }
        botSender.answerCallback(callbackQuery.getId(), null);
    }

    /*
     * Показывает или обновляет меню способов поиска.
     *
     * Если редактирование не удалось (сообщение старое/недоступно), сообщаем
     * пользователю, что меню не обновилось: молчать нельзя, иначе он решит,
     * что кнопка сломана.
     */
    private void showSearchMenu(CallbackQuery callbackQuery) {
        if (!callbackSupport.editOrSend(callbackQuery, CHOOSE_SEARCH_TEXT,
                keyboardFactory.getCardSearchMenuKeyboard())) {
            botSender.answerCallback(callbackQuery.getId(), BotMessages.MENU_UPDATE_FAILED);
            return;
        }
        botSender.answerCallback(callbackQuery.getId(), null);
    }
}
