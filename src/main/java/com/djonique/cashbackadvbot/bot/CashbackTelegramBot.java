package com.djonique.cashbackadvbot.bot;

import com.djonique.cashbackadvbot.bot.handler.CardHandler;
import com.djonique.cashbackadvbot.bot.handler.DonationHandler;
import com.djonique.cashbackadvbot.bot.handler.MenuHandler;
import com.djonique.cashbackadvbot.bot.handler.SetupDialogHandler;
import com.djonique.cashbackadvbot.bot.state.DialogState;
import com.djonique.cashbackadvbot.config.BotProperties;
import com.djonique.cashbackadvbot.domain.PaymentInbox;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.service.PaymentInboxService;
import com.djonique.cashbackadvbot.service.PaymentService;
import com.djonique.cashbackadvbot.service.UserService;
import com.djonique.cashbackadvbot.service.UserStateService;
import com.djonique.cashbackadvbot.util.LogUtils;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.AnswerPreCheckoutQuery;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.payments.PreCheckoutQuery;
import org.telegram.telegrambots.meta.api.objects.payments.SuccessfulPayment;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.BotSession;

import java.util.concurrent.*;
import java.util.stream.IntStream;

/*
 * Точка входа Telegram: принимает update и раскладывает их по обработчикам.
 *
 * Здесь три задачи, и все важны:
 *
 * - маршрутизация — понять, это команда, текст, callback или платёж;
 * - сохранение порядка — update одного чата идут в одну «полосу»,
 *       чтобы два быстрых сообщения не обогнали друг друга;
 * - изоляция ошибок — падение обработки одного update не должно ронять бота.
 *
 * Бизнес-логики здесь нет: бот только вызывает хендлеры и сервисы.
 */
@Component
@Slf4j
public class CashbackTelegramBot extends TelegramLongPollingBot {

    private static final String UNKNOWN_TEXT = "Я вас не понял. Нажмите /start";
    private static final String UNKNOWN_COMMAND_TEXT = "Неизвестная команда. Нажмите /start";
    private static final String ERROR_TEXT = "Что-то пошло не так. Попробуйте ещё раз или нажмите /start";
    private static final String PAYMENT_PENDING_TEXT =
            "Платёж получен, но пока не обработан. Мы уже разбираемся — спасибо за поддержку! ❤️";
    private static final String PRIVATE_CHAT_TYPE = "private";
    private static final String DONATION_AMOUNT_INVALID_TEXT =
            "Пожалуйста, введите целое число (например, 150):";
    private static final String DONATION_AMOUNT_TOO_SMALL_TEXT =
            "Минимальная сумма доната — 100 ₽ (ограничение Telegram). Введите другую сумму:";
    private static final String DONATION_AMOUNT_TOO_LARGE_TEXT =
            "Максимальная сумма доната — 100 000 ₽. Введите сумму поменьше.";
    private static final int DONATION_MIN_AMOUNT = 100;
    private static final int DONATION_MAX_AMOUNT = 100_000;
    /*
     * Небольшое число полос сохраняет порядок апдейтов одного чата.
     * Очередь ограничена, чтобы всплеск сообщений не привёл к OOM.
     */
    private static final int CHAT_LANES = 4;
    private static final int CHAT_QUEUE_CAPACITY = 64;

    private final BotProperties botProperties;
    private final MenuHandler menuHandler;
    private final SetupDialogHandler setupDialogHandler;
    private final CardHandler cardHandler;
    private final DonationHandler donationHandler;
    private final UserService userService;
    private final UserStateService userStateService;
    private final PaymentService paymentService;
    private final PaymentInboxService paymentInboxService;
    private final PaymentNotifier paymentNotifier;
    private final TelegramMessageSender messageSender;
    private final TelegramApiExecutor telegramApiExecutor;

    private final ExecutorService[] chatLanes;

    private volatile BotSession botSession;

    /*
     * Собирает бота и его зависимости.
     *
     * Явный конструктор, а не @RequiredArgsConstructor, нужен из-за
     * super(botToken): родителю токен передаётся до инициализации полей.
     * Здесь же messageSender.bind(this) связывает отправку сообщений
     * с этим экземпляром бота.
     */
    public CashbackTelegramBot(
            BotProperties botProperties,
            MenuHandler menuHandler,
            SetupDialogHandler setupDialogHandler,
            CardHandler cardHandler,
            DonationHandler donationHandler,
            UserService userService,
            UserStateService userStateService,
            PaymentService paymentService,
            PaymentInboxService paymentInboxService,
            PaymentNotifier paymentNotifier,
            TelegramMessageSender messageSender,
            TelegramApiExecutor telegramApiExecutor) {
        super(botProperties.getBotToken());
        this.botProperties = botProperties;
        this.menuHandler = menuHandler;
        this.setupDialogHandler = setupDialogHandler;
        this.cardHandler = cardHandler;
        this.donationHandler = donationHandler;
        this.userService = userService;
        this.userStateService = userStateService;
        this.paymentService = paymentService;
        this.paymentInboxService = paymentInboxService;
        this.paymentNotifier = paymentNotifier;
        this.messageSender = messageSender;
        this.telegramApiExecutor = telegramApiExecutor;
        this.messageSender.bind(this);
        /*
         * Полосы на чат: сохраняют порядок апдейтов одного чата, включая платежи.
         * Очередь ограничена, чтобы всплеск сообщений не привёл к OOM.
         * При переполнении задачу отбрасываем: блокировать общий поток
         * получения апдейтов нельзя — это остановит обработку всех чатов.
         */
        this.chatLanes = IntStream.range(0, CHAT_LANES)
                .mapToObj(i -> new ThreadPoolExecutor(
                        1,
                        1,
                        0L,
                        TimeUnit.MILLISECONDS,
                        new ArrayBlockingQueue<>(CHAT_QUEUE_CAPACITY),
                        Thread.ofPlatform().name("bot-chat-" + i).daemon().factory(),
                        (task, executor) -> log.warn(
                                "Очередь чата переполнена, update отброшен: lane={}", i)))
                .toArray(ExecutorService[]::new);
    }

    /*
     * Запоминает сессию long-polling, чтобы её можно было остановить при выходе.
     *
     * Вызывается конфигурацией бота после старта сессии. Без этой ссылки
     * приложение не смогло бы корректно завершить приём update.
     */
    public void bindSession(BotSession session) {
        this.botSession = session;
    }

    /*
     * Корректное завершение работы: останавливает сессию и полосы обработки.
     *
     * shutdownNow() прерывает ожидающие задачи, чтобы JVM не висела
     * на незавершённых потоках. Ошибка остановки сессии не должна мешать
     * завершению приложения, поэтому она только логируется.
     */
    @PreDestroy
    void shutdown() {
        BotSession session = botSession;
        if (session != null) {
            try {
                session.stop();
                log.info("BotSession остановлена");
            } catch (RuntimeException e) {
                log.warn("Не удалось остановить BotSession: {}", LogUtils.sanitize(e));
            }
        }
        for (ExecutorService lane : chatLanes) {
            lane.shutdownNow();
        }
    }

    /*
     * Имя бота для Telegram API.
     *
     * Берётся из конфигурации (BOT_USERNAME), а не хардкодится: имя
     * отличается на dev/prod и не должно попадать в исходники.
     */
    @Override
    public String getBotUsername() {
        return botProperties.getBotUsername();
    }

    /*
     * Колбэк библиотеки на каждый update от Telegram.
     *
     * Сам метод только страхует: любое исключение логируется, а пользователь
     * получает понятное сообщение об ошибке вместо тишины. Сама работа уходит
     * в полосу чата внутри #dispatch.
     */
    @Override
    public void onUpdateReceived(Update update) {
        try {
            dispatch(update);
        } catch (Exception e) {
            log.error("Не удалось обработать update id={}: {}",
                    update.getUpdateId(), LogUtils.sanitize(e));
            Long chatId = extractChatId(update);
            if (chatId != null) {
                messageSender.send(chatId, ERROR_TEXT, null);
            }
        }
    }

    /*
     * Определяет чат и передаёт update в его полосу обработки.
     *
     * Полоса выбирается как hash(chatId) % 4. Это гарантирует, что все
     * update одного чата выполняются последовательно (важно для FSM: иначе
     * «введите процент» и сам процент могли бы обработаться в обратном порядке),
     * а разные чаты не мешают друг другу. Update из групп отбрасывается раньше.
     */
    private void dispatch(Update update) {
        if (rejectNonPrivateChat(update)) {
            return;
        }
        Long chatId = routingChatId(update);
        if (chatId == null) {
            log.warn("Не удалось определить чат для update id={}", update.getUpdateId());
            return;
        }
        // Все update чата, включая платежи, идут в одну полосу: порядок сохраняется.
        int lane = Math.floorMod(chatId.hashCode(), chatLanes.length);
        chatLanes[lane].execute(() -> process(update));
    }

    /*
     * Достаёт chatId для выбора полосы, даже если в update нет сообщения.
     *
     * PreCheckoutQuery не содержит Message, поэтому chatId берём
     * из пользователя: в приватном чате это тот же идентификатор. Без этого
     * платёжные update попадали бы в случайную полосу и могли обогнать
     * обычные сообщения того же чата.
     */
    private Long routingChatId(Update update) {
        Long chatId = extractChatId(update);
        if (chatId != null) {
            return chatId;
        }
        if (update.hasPreCheckoutQuery() && update.getPreCheckoutQuery().getFrom() != null) {
            return update.getPreCheckoutQuery().getFrom().getId();
        }
        if (update.hasCallbackQuery() && update.getCallbackQuery().getFrom() != null) {
            return update.getCallbackQuery().getFrom().getId();
        }
        return null;
    }

    /*
     * Отвечает Telegram на запрос подтверждения платежа.
     *
     * Это последний момент, когда можно отклонить платёж: после подтверждения
     * деньги списываются. Поэтому любую ошибку проверки трактуем как отказ
     * («попробуйте позже»), а не как согласие — иначе можно случайно принять
     * платёж с неверной суммой.
     */
    private void handlePreCheckout(PreCheckoutQuery query) {
        log.info("Получен PreCheckoutQuery: id={}, currency={}, totalAmount={}",
                query.getId(), query.getCurrency(), query.getTotalAmount());
        Long payerChatId = query.getFrom() != null ? query.getFrom().getId() : null;
        boolean valid;
        try {
            valid = paymentService.validatePreCheckout(
                    query.getInvoicePayload(), query.getTotalAmount(), query.getCurrency(), payerChatId);
        } catch (RuntimeException e) {
            log.error("Ошибка проверки PreCheckoutQuery: id={}: {}",
                    query.getId(), LogUtils.sanitize(e));
            answerPreCheckout(query.getId(), false, "Временная ошибка, попробуйте позже");
            return;
        }
        if (valid) {
            answerPreCheckout(query.getId(), true, null);
        } else {
            log.warn("Отклонён PreCheckoutQuery: id={}, currency={}, totalAmount={}",
                    query.getId(), query.getCurrency(), query.getTotalAmount());
            answerPreCheckout(query.getId(), false, "Некорректный платёж");
        }
    }

    /*
     * Отправляет ответ на pre-checkout с ретраями.
     *
     * Ошибку только логируем: Telegram сам отклонит платёж по таймауту, если
     * ответа не будет. Пробрасывать исключение выше смысла нет — пользователь
     * всё равно увидит отказ от Telegram.
     */
    private void answerPreCheckout(String queryId, boolean ok, String errorMessage) {
        try {
            telegramApiExecutor.executeWithRetry(this,
                    sender -> sender.execute(new AnswerPreCheckoutQuery(queryId, ok, errorMessage)));
            log.info("Ответ на PreCheckoutQuery отправлен: id={}, ok={}", queryId, ok);
        } catch (TelegramApiException e) {
            log.error("Не удалось ответить на PreCheckoutQuery: id={}: {}",
                    queryId, LogUtils.sanitize(e));
        }
    }

    /*
     * Разбирает update внутри полосы чата.
     *
     * Порядок проверок повторяет приоритет событий: платёж важнее текста,
     * callback — отдельная ветка. Если обработка упала, пользователь получает
     * общее сообщение об ошибке, а бот продолжает принимать следующие update.
     */
    private void process(Update update) {
        try {
            if (update.hasPreCheckoutQuery()) {
                handlePreCheckout(update.getPreCheckoutQuery());
            } else if (update.hasMessage() && update.getMessage().hasSuccessfulPayment()) {
                handleSuccessfulPayment(update.getMessage());
            } else if (update.hasMessage() && update.getMessage().hasText()) {
                handleTextMessage(update.getMessage());
            } else if (update.hasCallbackQuery()) {
                menuHandler.handleCallback(update.getCallbackQuery());
            }
        } catch (Exception e) {
            log.error("Ошибка обработки update id={}: {}",
                    update.getUpdateId(), LogUtils.sanitize(e));
            Long chatId = extractChatId(update);
            if (chatId != null) {
                messageSender.send(chatId, ERROR_TEXT, null);
            }
        }
    }

    /*
     * Обрабатывает успешный платёж по принципу inbox-first.
     *
     * Сначала фиксируем факт оплаты в payment_inbox, и только потом
     * трогаем бизнес-данные. Если запись в inbox не удалась — деньги Telegram уже
     * списал, поэтому пишем CRITICAL и честно сообщаем пользователю о задержке.
     *
     * Дальше идут два независимых шага: учёт платежа и отметка «обработано».
     * Падение второго не отменяет первый — платёж уже записан, а отметку снимет
     * фоновая задача.
     */
    private void handleSuccessfulPayment(Message message) {
        SuccessfulPayment payment = message.getSuccessfulPayment();
        long totalAmount = payment.getTotalAmount() == null ? 0L : payment.getTotalAmount();
        log.info("Успешный платёж: chatId={}, totalAmount={}, currency={}",
                LogUtils.maskChatId(message.getChatId()), totalAmount, payment.getCurrency());

        PaymentInbox inbox = saveToInbox(message, payment, totalAmount);
        if (inbox == null) {
            messageSender.send(message.getChatId(), PAYMENT_PENDING_TEXT, null);
            return;
        }

        boolean registered;
        try {
            registered = paymentService.processPayment(inbox);
        } catch (RuntimeException e) {
            // processed_at останется NULL — платёж подберёт PaymentInboxProcessor.
            log.error("Платёж в inbox есть, но не обработан; повторит фолбэк-джоба: " +
                            "id={}, chargeId={}: {}",
                    inbox.getId(), inbox.getTelegramChargeId(), LogUtils.sanitize(e));
            messageSender.send(message.getChatId(), PAYMENT_PENDING_TEXT, null);
            return;
        }

        try {
            paymentInboxService.markProcessed(inbox.getId());
        } catch (RuntimeException e) {
            // Деньги уже учтены; просроченную отметку снимет фолбэк-джоба.
            log.error("Не удалось отметить платёж обработанным: id={}, chargeId={}: {}",
                    inbox.getId(), inbox.getTelegramChargeId(), LogUtils.sanitize(e));
        }

        if (registered) {
            paymentNotifier.sendThanks(message.getChatId(), payment.getCurrency(),
                    payment.getTelegramPaymentChargeId());
        } else {
            log.info("Повторный или отложенный successful_payment: chatId={}, chargeId={}",
                    LogUtils.maskChatId(message.getChatId()),
                    payment.getTelegramPaymentChargeId());
        }
    }

    /*
     * Идемпотентно фиксирует платёж в inbox.
     *
     * Вставка идёт через insert ... on conflict do nothing, поэтому
     * повторная доставка update не создаёт дубль. Ретраев здесь нет: при
     * недоступной БД ожидание connection timeout блокировало бы чат-полосу
     * на минуты. Повторную обработку выполнит фоновый PaymentInboxProcessor.
     *
     * Возвращает: сохранённая запись или null, если записать не удалось
     *         (это критичный случай — нужна ручная сверка)
     */
    private PaymentInbox saveToInbox(Message message, SuccessfulPayment payment, long totalAmount) {
        String chargeId = payment.getTelegramPaymentChargeId();
        try {
            return paymentInboxService.save(
                    message.getChatId(),
                    username(message),
                    chargeId,
                    payment.getProviderPaymentChargeId(),
                    totalAmount,
                    payment.getCurrency(),
                    payment.getInvoicePayload());
        } catch (RuntimeException e) {
            // Худший сценарий: факт оплаты есть только в Telegram — нужна ручная сверка.
            log.error("КРИТИЧНО: платёж не попал в payment_inbox — " +
                            "сверьте вручную в Telegram: chatId={}, chargeId={}, amount={}, currency={}, payload={}: {}",
                    LogUtils.maskChatId(message.getChatId()),
                    chargeId,
                    totalAmount,
                    payment.getCurrency(),
                    payment.getInvoicePayload(),
                    LogUtils.sanitize(e));
            return null;
        }
    }

    /*
     * Обрабатывает текстовое сообщение: команду или ввод в текущем диалоге.
     *
     * Если это не команда, состояние FSM решает, куда отдать текст: ввод суммы
     * доната, поиск карты или ввод процента. Неизвестное состояние — не повод
     * молчать, поэтому пользователь получает подсказку нажать /start.
     */
    private void handleTextMessage(Message message) {
        String text = message.getText().trim();
        String command = resolveCommand(text);
        if (command != null) {
            menuHandler.handleCommand(command, message.getChatId(), username(message));
            return;
        }
        if (text.startsWith("/")) {
            messageSender.send(message.getChatId(), UNKNOWN_COMMAND_TEXT, null);
            return;
        }

        UserRef user = userService.findOrCreate(message.getChatId(), username(message));
        DialogState state = userStateService.getState(user.id());

        if (state == DialogState.ENTERING_DONATION_AMOUNT) {
            handleDonationAmountInput(user, message.getChatId(), text);
        } else if (state == DialogState.AWAITING_CARD_QUERY
                || state == DialogState.IDLE) {
            cardHandler.handleInput(user, text, state);
        } else if (state == DialogState.ENTERING_PERCENT) {
            setupDialogHandler.handlePercentInput(user, text);
        } else {
            messageSender.send(message.getChatId(), UNKNOWN_TEXT, null);
        }
    }

    /*
     * Проверяет введённую сумму доната и выставляет счёт.
     *
     * Границы 100–100 000 ₽ заданы Telegram, а не нами. Проверяем до вызова API,
     * чтобы не гонять заведомо отклоняемый запрос и сразу объяснить пользователю,
     * что не так с его числом.
     */
    private void handleDonationAmountInput(UserRef user, Long chatId, String text) {
        int amount;
        try {
            amount = Integer.parseInt(text);
        } catch (NumberFormatException e) {
            messageSender.send(chatId, DONATION_AMOUNT_INVALID_TEXT, null);
            return;
        }

        if (amount < DONATION_MIN_AMOUNT) {
            messageSender.send(chatId, DONATION_AMOUNT_TOO_SMALL_TEXT, null);
            return;
        }
        if (amount > DONATION_MAX_AMOUNT) {
            messageSender.send(chatId, DONATION_AMOUNT_TOO_LARGE_TEXT, null);
            return;
        }

        if (!paymentService.sendFiatInvoice(chatId, "Донат " + amount + " руб", amount, this)) {
            messageSender.send(chatId, ERROR_TEXT, null);
            return;
        }
        /*
         * Инвойс отправлен — промпт «Введите сумму» больше не нужен.
         * Один метод читает состояние один раз и удаляет и промпт, и запись FSM.
         */
        donationHandler.clearStateAndDeletePrompt(user, chatId);
    }

    /*
     * Отбрасывает сообщения из групп и каналов.
     *
     * Бот задуман как личный помощник: настройки и платежи привязаны к приватному
     * чату. В группе отвечать на каждое сообщение означало бы спамить, поэтому
     * такие update молча игнорируются.
     *
     * Возвращает: true, если update нужно отбросить
     */
    private boolean rejectNonPrivateChat(Update update) {
        Message message = extractMessage(update);
        if (message == null || message.getChat() == null) {
            return false;
        }
        String chatType = message.getChat().getType();
        if (PRIVATE_CHAT_TYPE.equals(chatType)) {
            return false;
        }
        log.warn("Отклонено сообщение из неподдерживаемого чата: chatId={}, type={}",
                LogUtils.maskChatId(message.getChatId()), chatType);
        // В группах/каналах молчим: ответ на каждое сообщение превращает бота в спамера.
        return true;
    }

    /*
     * Достаёт сообщение из update любого поддерживаемого типа.
     *
     * Для callback сообщение лежит в отдельном поле. Возвращает null,
     * если сообщения нет: вызывающий код обязан это учитывать (например, у
     * платежей сообщение есть всегда, а у некоторых callback — нет).
     */
    private Message extractMessage(Update update) {
        if (update.hasMessage()) {
            return update.getMessage();
        }
        if (update.hasCallbackQuery()) {
            CallbackQuery callbackQuery = update.getCallbackQuery();
            if (callbackQuery.getMessage() instanceof Message message) {
                return message;
            }
        }
        return null;
    }

    /*
     * Распознаёт поддерживаемую команду в тексте.
     *
     * Возвращает внутреннее имя команды ("start", "menu") либо
     * null: так хендлер не зависит от синтаксиса Telegram. Сравнение идёт
     * по точному списку, поэтому случайный текст с «/» не считается командой.
     */
    private String resolveCommand(String text) {
        /*
         * Сначала берём только первый токен: команда может идти с аргументом
         * через пробел (/start payload), и '@' в аргументе не должен
         * обрезать саму команду. Упоминание бота (@BotName) отрезаем уже
         * внутри токена.
         */
        String command = text.trim().split("\\s+", 2)[0];
        int mentionIndex = command.indexOf('@');
        if (command.startsWith("/") && mentionIndex > 0) {
            command = command.substring(0, mentionIndex);
        }

        return switch (command) {
            case "/start" -> "start";
            case "/menu" -> "menu";
            case "/settings" -> "settings";
            case "/help" -> "help";
            case "/donate" -> "donate";
            case "/share" -> "share";
            default -> null;
        };
    }

    /*
     * Достаёт username отправителя.
     *
     * Может быть null: не у всех пользователей он задан. Это нормально —
     * в БД колонка nullable, а upsert не перетирает последнее известное значение.
     */
    private String username(Message message) {
        return message.getFrom() != null ? message.getFrom().getUserName() : null;
    }

    /*
     * Достаёт chatId из update для логирования и ответа об ошибке.
     *
     * В отличие от #routingChatId, здесь намеренно не смотрим в
     * PreCheckoutQuery: для сообщения об ошибке нужен именно чат,
     * а платёжные update обрабатываются отдельно и не доходят до этой ветки.
     */
    private Long extractChatId(Update update) {
        if (update.hasMessage()) {
            return update.getMessage().getChatId();
        }
        if (update.hasCallbackQuery() && update.getCallbackQuery().getMessage() != null) {
            return update.getCallbackQuery().getMessage().getChatId();
        }
        return null;
    }
}
