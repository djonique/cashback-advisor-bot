package com.djonique.cashbackadvbot.bot.handler;

import com.djonique.cashbackadvbot.bot.BotMessages;
import com.djonique.cashbackadvbot.bot.BotSender;
import com.djonique.cashbackadvbot.bot.CallbackData;
import com.djonique.cashbackadvbot.bot.FixedDonation;
import com.djonique.cashbackadvbot.bot.keyboard.KeyboardFactory;
import com.djonique.cashbackadvbot.bot.state.DialogState;
import com.djonique.cashbackadvbot.dto.DonationPromptContext;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.exception.ValidationException;
import com.djonique.cashbackadvbot.service.PaymentService;
import com.djonique.cashbackadvbot.service.UserStateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.bots.AbsSender;

import java.util.Set;

/*
 * Донаты: меню поддержки, звёзды Telegram и фиксированные/произвольные суммы.
 *
 * Здесь три разных платёжных сценария, и все они сводятся к одному вызову
 * PaymentService — разница только в том, откуда берётся сумма:
 *
 * - звёзды — сумма приходит из callback и проверяется по белому списку;
 * - фиксированный донат — сумма берётся из FixedDonation;
 * - произвольный — пользователь вводит число текстом, поэтому нужен FSM
 *       и служебное сообщение-приглашение.
 *
 * Служебный промпт «введите сумму» принадлежит этому классу, поэтому и сброс
 * состояния вместе с удалением промпта живёт здесь — роутер вызывает
 * #clearStateAndDeletePrompt.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DonationHandler {

    private static final String CHAT_ERROR_TEXT = "Не удалось определить чат";
    private static final String DONATION_MENU_TEXT = "Ваша поддержка очень важна. Выберите формат:";
    private static final String STARS_MENU_TEXT = "Выберите количество звезд для поддержки проекта:";
    private static final String STARS_TITLE = "Донат звездами Telegram";
    private static final String INVALID_AMOUNT_TEXT = "Некорректная сумма";
    private static final String INVOICE_ERROR_TEXT = "Не удалось выставить счёт, попробуйте позже";
    private static final Set<Integer> STARS_AMOUNTS = Set.of(1, 5, 10, 25, 50, 100);
    private static final String DONATION_TITLE_TEMPLATE = "Донат %d руб";
    private static final String DONATION_AMOUNT_PROMPT =
            "Введите сумму доната в рублях (целое число, минимум 100 ₽):";
    private static final String SEND_ERROR_TEXT = "Не удалось отправить сообщение";

    private final BotSender botSender;
    private final KeyboardFactory keyboardFactory;
    private final CallbackSupport callbackSupport;
    private final UserStateService userStateService;
    private final PaymentService paymentService;
    private final ObjectProvider<AbsSender> absSenderProvider;

    /*
     * Отправляет меню доната новым сообщением.
     *
     * Используется командой /donate, когда редактировать нечего:
     * команда приходит текстом, а не нажатием на кнопку.
     */
    public void sendMenu(Long chatId) {
        botSender.send(chatId, DONATION_MENU_TEXT, keyboardFactory.getDonationMenuKeyboard());
    }

    /*
     * Показывает меню доната по нажатию кнопки.
     *
     * Обновляет текущее сообщение; если Telegram не дал это сделать — сообщает
     * пользователю, что меню не обновилось.
     */
    public void showMenu(CallbackQuery callbackQuery) {
        if (!callbackSupport.editOrSend(callbackQuery, DONATION_MENU_TEXT,
                keyboardFactory.getDonationMenuKeyboard())) {
            botSender.answerCallback(callbackQuery.getId(), BotMessages.MENU_UPDATE_FAILED);
            return;
        }
        botSender.answerCallback(callbackQuery.getId(), null);
    }

    /*
     * Показывает выбор количества звёзд.
     *
     * Список сумм фиксирован, чтобы пользователь не вводил число вручную:
     * для звёзд это лишний шаг и лишние ошибки ввода.
     */
    public void showStarsMenu(CallbackQuery callbackQuery) {
        if (!callbackSupport.editOrSend(callbackQuery, STARS_MENU_TEXT,
                keyboardFactory.getStarsMenuKeyboard())) {
            botSender.answerCallback(callbackQuery.getId(), BotMessages.MENU_UPDATE_FAILED);
            return;
        }
        botSender.answerCallback(callbackQuery.getId(), null);
    }

    /*
     * Выставляет счёт в звёздах на выбранную сумму.
     *
     * Сумма из callback проверяется по #STARS_AMOUNTS: callback-данные
     * приходят из клиента, и доверять им нельзя. Неизвестная сумма — отказ без
     * обращения к Telegram.
     */
    public void handleStarsDonation(CallbackQuery callbackQuery, String data) {
        Long chatId = callbackSupport.getChatId(callbackQuery);
        if (chatId == null) {
            botSender.answerCallback(callbackQuery.getId(), CHAT_ERROR_TEXT);
            return;
        }

        Integer amount = parseStarsAmount(data);
        if (amount == null || !STARS_AMOUNTS.contains(amount)) {
            botSender.answerCallback(callbackQuery.getId(), INVALID_AMOUNT_TEXT);
            return;
        }

        if (!paymentService.sendStarsInvoice(chatId, STARS_TITLE, amount,
                absSenderProvider.getObject())) {
            botSender.answerCallback(callbackQuery.getId(), INVOICE_ERROR_TEXT);
            return;
        }
        botSender.answerCallback(callbackQuery.getId(), null);
    }

    /*
     * Выставляет счёт на фиксированную сумму в рублях.
     *
     * Соответствие «callback → сумма» берётся из FixedDonation, поэтому
     * подделать сумму через callback невозможно: клиент присылает только ключ.
     */
    public void handleFixedDonation(CallbackQuery callbackQuery, String data) {
        Long chatId = callbackSupport.getChatId(callbackQuery);
        if (chatId == null) {
            botSender.answerCallback(callbackQuery.getId(), CHAT_ERROR_TEXT);
            return;
        }

        FixedDonation donation = FixedDonation.fromCallback(data).orElse(null);
        if (donation == null) {
            botSender.answerCallback(callbackQuery.getId(), INVALID_AMOUNT_TEXT);
            return;
        }

        String title = String.format(DONATION_TITLE_TEMPLATE, donation.getAmountRub());
        if (!paymentService.sendFiatInvoice(chatId, title, donation.getAmountRub(),
                absSenderProvider.getObject())) {
            botSender.answerCallback(callbackQuery.getId(), INVOICE_ERROR_TEXT);
            return;
        }
        botSender.answerCallback(callbackQuery.getId(), null);
    }

    /*
     * Начинает ввод произвольной суммы.
     *
     * Отправляет служебное сообщение-приглашение и запоминает его id в контексте
     * состояния. Позже роутер удалит этот промпт при любом действии вне сценария,
     * чтобы в чате не оставалось «висящих» подсказок.
     */
    public void handleCustomDonation(CallbackQuery callbackQuery, UserRef user) {
        Long chatId = callbackSupport.getChatId(callbackQuery);
        if (user == null || chatId == null) {
            botSender.answerCallback(callbackQuery.getId(), CHAT_ERROR_TEXT);
            return;
        }

        // Роутер уже сбросил состояние и удалил старый промпт перед вызовом.
        Integer promptMessageId = botSender.sendWithMessageId(chatId, DONATION_AMOUNT_PROMPT, null);
        if (promptMessageId == null) {
            botSender.answerCallback(callbackQuery.getId(), SEND_ERROR_TEXT);
            return;
        }

        userStateService.setState(user.id(), DialogState.ENTERING_DONATION_AMOUNT,
                new DonationPromptContext(promptMessageId));
        botSender.answerCallback(callbackQuery.getId(), null);
    }

    /*
     * Полный сброс диалога перед любым действием вне мастера настройки:
     * одно чтение состояния на callback, DELETE — только если состояние есть.
     * Живёт здесь, потому что промпт «введите сумму» принадлежит этому классу.
     *
     * Лишний SELECT здесь сознательно не оптимизируется: без чтения нельзя
     * понять, нужно ли удалять сообщение, а удалять наугад — значит терять
     * чужие сообщения из чата.
     */
    public void clearStateAndDeletePrompt(UserRef user, Long chatId) {
        if (user == null) {
            return;
        }
        DialogState state = userStateService.getState(user.id());
        if (state == DialogState.IDLE) {
            return;
        }
        if (state == DialogState.ENTERING_DONATION_AMOUNT) {
            deletePrompt(user, chatId);
        }
        userStateService.clearState(user.id());
    }

    /*
     * Удаляет служебное сообщение «введите сумму». Вызывается только когда
     * состояние уже прочитано вызывающим кодом.
     *
     * Контекст может быть повреждён (например, после ручной правки БД),
     * поэтому ошибку разбора ловим и только логируем: сброс состояния важнее
     * удаления одного сообщения.
     */
    private void deletePrompt(UserRef user, Long chatId) {
        if (chatId == null) {
            return;
        }
        try {
            userStateService.getContext(user.id(), DonationPromptContext.class)
                    .map(DonationPromptContext::promptMessageId)
                    .ifPresent(messageId -> botSender.deleteMessage(chatId, messageId));
        } catch (ValidationException e) {
            log.warn("Не удалось прочитать контекст доната: userId={}", user.id());
        }
    }

    /*
     * Достаёт количество звёзд из callback-данных.
     *
     * Возвращает null при любом мусоре вместо исключения: вызывающий код
     * ответит «некорректная сумма», и бот продолжит работать.
     */
    private Integer parseStarsAmount(String data) {
        try {
            return Integer.valueOf(data.substring(CallbackData.DONATE_STAR_PREFIX.length()));
        } catch (NumberFormatException e) {
            log.warn("Некорректное количество звезд в callback: '{}'", data);
            return null;
        }
    }
}
