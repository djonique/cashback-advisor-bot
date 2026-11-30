package com.djonique.cashbackadvbot.bot.handler;

import com.djonique.cashbackadvbot.bot.BotMessages;
import com.djonique.cashbackadvbot.bot.BotSender;
import com.djonique.cashbackadvbot.bot.CallbackData;
import com.djonique.cashbackadvbot.bot.keyboard.KeyboardFactory;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.service.UserService;
import com.djonique.cashbackadvbot.util.LogUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;

/*
 * Единая точка входа для команд и callback-кнопок.
 *
 * Роутер только выбирает хендлер и сбрасывает FSM-состояние; вся бизнес-логика
 * живёт в специализированных классах. Это позволяет добавлять новые экраны,
 * не трогая CashbackTelegramBot.
 *
 * Пользователь резолвится здесь один раз на update: раньше каждый хендлер
 * повторял upsert, и на одно нажатие кнопки уходило два запроса в app_user.
 *
 * Ветвление идёт по точным значениям callback, а всё, что содержит параметр
 * (id банка, зоны, сумма), уходит в #handlePrefixedCallback — иначе
 * switch разросся бы до сотни вариантов.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MenuHandler {

    private static final String INVALID_CALLBACK_TEXT = "Некорректный запрос";
    private static final String CALLBACK_ERROR_TEXT = "Произошла ошибка, попробуйте позже";
    private static final String START_TEXT = """
            👋 Привет! Я помогу выбрать самую выгодную карту для ваших покупок.
            
            Чтобы я смог дать точный совет, давайте настроим ваш профиль:
            
            1. Нажмите «⚙️ Настроить кешбэк» и выберите категории, по которым вам начисляют кешбэк в этом месяце, указав проценты.
            
            2. Просто отправьте мне название магазина, категорию или МСС-код, и я скажу, какой картой выгоднее оплатить.
            """;
    private static final String MENU_TEXT =
            "Отправьте сообщение с названием магазина, категорию кешбэка или МСС-код";
    private static final String SHARE_TEXT =
            "🤝 Поделитесь ботом с друзьями! Пусть они тоже выбирают карты с умом:";

    private final UserService userService;
    private final BotSender botSender;
    private final CallbackSupport callbackSupport;
    private final KeyboardFactory keyboardFactory;
    private final HelpHandler helpHandler;
    private final DonationHandler donationHandler;
    private final NewCardHandler newCardHandler;
    private final MySelectionsHandler mySelectionsHandler;
    private final CardSearchHandler cardSearchHandler;
    private final SetupHandler setupHandler;
    private final SettingsHandler settingsHandler;

    /*
     * Обрабатывает текстовую команду.
     *
     * Перед любым действием сбрасываем незавершённый диалог: команда — это явный
     * выход из сценария. Исключение — сам мастер настройки: он восстанавливается
     * из контекста, но вызов /start всё равно должен начинать с чистого листа.
     *
     * Параметр command: внутреннее имя команды, полученное из текста
     * Параметр chatId: чат для ответа
     * Параметр username: имя из Telegram (может быть null)
     */
    public void handleCommand(String command, Long chatId, String username) {
        UserRef user = userService.findOrCreate(chatId, username);
        donationHandler.clearStateAndDeletePrompt(user, chatId);
        switch (command) {
            case "start" -> sendStart(chatId, user);
            case "menu" -> sendMenu(chatId, user);
            case "settings" -> setupHandler.openBankSelection(user, chatId);
            case "help" -> helpHandler.sendHelp(chatId);
            case "donate" -> donationHandler.sendMenu(chatId);
            case "share" -> sendShare(chatId);
            default -> log.warn("Неизвестная команда: {}", command);
        }
    }

    /*
     * Обрабатывает нажатие inline-кнопки с гарантированным ответом Telegram.
     *
     * Telegram ждёт ответа на callback: без него у клиента висит «крутилка»,
     * а пользователь жмёт кнопку повторно. Поэтому ошибку логируем, но callback
     * всегда закрываем — даже если внутри всё сломалось.
     */
    public void handleCallback(CallbackQuery callbackQuery) {
        try {
            routeCallback(callbackQuery);
        } catch (RuntimeException e) {
            /*
             * Telegram ждёт ответ на callback: без answerCallback у клиента
             * висит «крутилка», а пользователь жмёт кнопку повторно.
             * Ошибку логируем и всегда закрываем callback.
             */
            log.error("Ошибка обработки callback id={}: {}",
                    callbackQuery.getId(), LogUtils.sanitize(e));
            log.debug("Детали ошибки callback id={}", callbackQuery.getId(), e);
            botSender.answerCallback(callbackQuery.getId(), CALLBACK_ERROR_TEXT);
        }
    }

    /*
     * Определяет, какому хендлеру отдать нажатие.
     *
     * Состояние мастера сохраняется только для его собственных callback'ов
     * (#isSetupCallback). Любое другое нажатие — выход из мастера, поэтому
     * перед ним сбрасываем диалог и удаляем служебный промпт доната.
     *
     * Неизвестный callback не считается аварией: кнопка могла остаться в старом
     * сообщении после обновления бота. Отвечаем «кнопка устарела».
     */
    private void routeCallback(CallbackQuery callbackQuery) {
        String data = callbackQuery.getData();
        if (data == null) {
            log.warn("Callback без data: id={}", callbackQuery.getId());
            botSender.answerCallback(callbackQuery.getId(), INVALID_CALLBACK_TEXT);
            return;
        }

        UserRef user = callbackSupport.resolveUser(callbackQuery);
        Long chatId = callbackSupport.getChatId(callbackQuery);

        // Состояние настройки сохраняют только шаги самого мастера.
        if (!isSetupCallback(data)) {
            donationHandler.clearStateAndDeletePrompt(user, chatId);
        }

        switch (data) {
            case CallbackData.MENU_MAIN -> showMainMenu(callbackQuery, user);
            case CallbackData.MENU_CHOOSE -> cardSearchHandler.handleChoose(callbackQuery, user);
            case CallbackData.CARD_MENU -> cardSearchHandler.handleMenu(callbackQuery, user);
            case CallbackData.CARD_BY_CATEGORY -> cardSearchHandler.handleCardByCategory(callbackQuery, user);
            case CallbackData.CARD_BY_MCC -> cardSearchHandler.handleCardByMcc(callbackQuery, user);
            case CallbackData.CARD_BY_STORE -> cardSearchHandler.handleCardByStore(callbackQuery, user);
            case CallbackData.MENU_SETUP -> setupHandler.handleSetup(callbackQuery, user);
            case CallbackData.MENU_MY_SELECTIONS -> mySelectionsHandler.show(callbackQuery, user);
            case CallbackData.SETUP_DONE -> setupHandler.handleDone(callbackQuery, user);
            case CallbackData.NOTIFY_TOGGLE -> settingsHandler.toggleNotifications(callbackQuery, user);
            case CallbackData.ZONE_MENU -> settingsHandler.showTimeZones(callbackQuery, user);
            case CallbackData.MENU_NEW_CARD -> newCardHandler.showMenu(callbackQuery);
            case CallbackData.MENU_SUPPORT -> donationHandler.showMenu(callbackQuery);
            case CallbackData.DONATE_STARS -> donationHandler.showStarsMenu(callbackQuery);
            case CallbackData.SUPPORT_100,
                 CallbackData.SUPPORT_299,
                 CallbackData.SUPPORT_500 -> donationHandler.handleFixedDonation(callbackQuery, data);
            case CallbackData.SUPPORT_CUSTOM -> donationHandler.handleCustomDonation(callbackQuery, user);
            case CallbackData.MENU_HELP -> helpHandler.handleMenu(callbackQuery);
            case CallbackData.HELP_GENERAL, CallbackData.HELP_SETUP, CallbackData.HELP_STORE,
                 CallbackData.HELP_CATEGORY, CallbackData.HELP_MCC -> helpHandler.handleHelp(callbackQuery, data);
            default -> handlePrefixedCallback(data, callbackQuery, user);
        }
    }

    /*
     * Отвечает на /start: приветствие и инструкция.
     *
     * Пользователь к этому моменту уже создан в БД (findOrCreate выше),
     * поэтому клавиатура может показать его настройки и текущий месяц.
     */
    private void sendStart(Long chatId, UserRef user) {
        log.info("Обработан /start: userId={}", user.id());
        botSender.send(chatId, START_TEXT, keyboardFactory.getMainMenuKeyboard(user));
    }

    /*
     * Отвечает на /menu: короткая подсказка и главное меню.
     *
     * Отдельно от /start, потому что пользователь уже знает правила и
     * не нуждается в длинной инструкции.
     */
    private void sendMenu(Long chatId, UserRef user) {
        log.info("Обработан /menu: userId={}", user.id());
        botSender.send(chatId, MENU_TEXT, keyboardFactory.getMainMenuKeyboard(user));
    }

    /*
     * Отвечает на /share: кнопка «Отправить друзьям».
     *
     * Это URL-кнопка Telegram, а не наш callback: нажатие открывает системный
     * диалог «Поделиться», поэтому до бота оно не доходит.
     */
    private void sendShare(Long chatId) {
        botSender.send(chatId, SHARE_TEXT, keyboardFactory.getShareKeyboard());
    }

    /*
     * Показывает главное меню (кнопка «Назад в меню»).
     *
     * Обновляет сообщение под кнопкой; при неудаче сообщает, что меню не удалось
     * обновить, — пользователь не должен остаться с ощущением «кнопка мертва».
     */
    private void showMainMenu(CallbackQuery callbackQuery, UserRef user) {
        if (!callbackSupport.editOrSend(callbackQuery, MENU_TEXT,
                keyboardFactory.getMainMenuKeyboard(user))) {
            botSender.answerCallback(callbackQuery.getId(), BotMessages.MENU_UPDATE_FAILED);
            return;
        }
        botSender.answerCallback(callbackQuery.getId(), null);
    }

    /*
     * Определяет, что callback принадлежит мастеру настройки.
     *
     * Зачем: мастер — единственный сценарий, который должен переживать нажатия
     * кнопок. Все остальные callback'и считаются «выходом» и сбрасывают FSM.
     * Список ведётся вручную, поэтому при добавлении шага мастера его нужно
     * дополнить — иначе новые кнопки будут сбрасывать контекст.
     */
    private boolean isSetupCallback(String data) {
        return data.equals(CallbackData.SETUP_DONE)
                || data.equals(CallbackData.NOTIFY_TOGGLE)
                || data.equals(CallbackData.ZONE_MENU)
                || data.startsWith(CallbackData.ZONE_SET_PREFIX)
                || data.startsWith(CallbackData.SETUP_BANK_PREFIX)
                || data.startsWith(CallbackData.SETUP_TOGGLE_PREFIX);
    }

    /*
     * Разбирает callback'и с параметром по префиксу.
     *
     * startsWith здесь безопасен, потому что все префиксы уникальны и
     * заканчиваются двоеточием. Порядок проверок не важен, но для читаемости
     * сгруппирован по сценариям: донаты, новые карты, мастер, часовой пояс.
     * Неизвестный префикс — «кнопка устарела», а не ошибка.
     */
    private void handlePrefixedCallback(String data, CallbackQuery callbackQuery, UserRef user) {
        if (data.startsWith(CallbackData.DONATE_STAR_PREFIX)) {
            donationHandler.handleStarsDonation(callbackQuery, data);
        } else if (data.startsWith(CallbackData.NEW_CARD_PREFIX)) {
            newCardHandler.handleBankSelected(callbackQuery, data);
        } else if (data.startsWith(CallbackData.SETUP_BANK_PREFIX)) {
            setupHandler.handleBankSelected(data, callbackQuery, user);
        } else if (data.startsWith(CallbackData.SETUP_TOGGLE_PREFIX)) {
            setupHandler.handleCategoryToggle(data, callbackQuery, user);
        } else if (data.startsWith(CallbackData.ZONE_SET_PREFIX)) {
            settingsHandler.selectTimeZone(data, callbackQuery, user);
        } else {
            log.warn("Неизвестный callback: {}", data);
            botSender.answerCallback(callbackQuery.getId(), BotMessages.STALE_BUTTON);
        }
    }
}
