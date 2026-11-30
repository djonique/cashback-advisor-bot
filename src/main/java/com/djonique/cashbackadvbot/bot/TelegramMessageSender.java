package com.djonique.cashbackadvbot.bot;

import com.djonique.cashbackadvbot.util.LogUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.DeleteMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageReplyMarkup;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboard;
import org.telegram.telegrambots.meta.bots.AbsSender;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.exceptions.TelegramApiRequestException;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

/*
 * Реализация BotSender поверх Telegram Bot API.
 *
 * Особенность: бот и отправитель — один и тот же объект, но на момент создания
 * бина он ещё не связан с сессией. Поэтому AbsSender хранится в
 * AtomicReference и подставляется позже через #bind.
 *
 * Все методы ловят TelegramApiException и логируют её: отправка сообщения
 * — побочный эффект относительно бизнес-операции, и её сбой не должен откатывать
 * сохранённые настройки или платёж.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TelegramMessageSender implements BotSender {

    private final TelegramApiExecutor telegramApiExecutor;
    private final AtomicReference<AbsSender> sender = new AtomicReference<>();

    /*
     * Связывает отправителя с конкретным ботом.
     *
     * Вызывается из конструктора CashbackTelegramBot: только там известен
     * объект, умеющий реально отправлять запросы. AtomicReference выбран
     * потому, что вызов происходит при старте, а читают его рабочие потоки.
     */
    public void bind(AbsSender sender) {
        this.sender.set(sender);
    }

    @Override
    public boolean send(Long chatId, String text, ReplyKeyboard keyboard) {
        return sendAndGetMessage(chatId, text, keyboard) != null;
    }

    /*
     * Рассылка должна отличать «пользователь заблокировал бота» (403)
     * от временной ошибки: первого больше не выбираем, второго — повторяем
     * в следующий тик.
     *
     * Именно поэтому здесь не используется обычный send(): boolean потерял бы
     * причину сбоя, и заблокированный пользователь остался бы в рассылке навсегда.
     */
    @Override
    public SendOutcome sendOutcome(Long chatId, String text, ReplyKeyboard keyboard) {
        SendMessage message = buildMessage(chatId, text, keyboard);
        try {
            telegramApiExecutor.executeWithRetry(sender(), s -> s.execute(message));
            return SendOutcome.SENT;
        } catch (TelegramApiException e) {
            if (isBlocked(e)) {
                log.info("Пользователь заблокировал бота: chatId={}",
                        LogUtils.maskChatId(chatId));
                return SendOutcome.BLOCKED;
            }
            log.error("Не удалось отправить сообщение chatId={}: {}",
                    LogUtils.maskChatId(chatId), LogUtils.sanitize(e));
            return SendOutcome.FAILED;
        }
    }

    /*
     * Отправляет сообщение и отдаёт его id.
     *
     * id нужен, чтобы потом удалить подсказку (например, «введите сумму доната»).
     * Если Telegram не ответил, возвращаем null: вызывающий код просто
     * не сможет удалить сообщение, но сценарий продолжится.
     */
    @Override
    public Integer sendWithMessageId(Long chatId, String text, ReplyKeyboard keyboard) {
        Message sent = sendAndGetMessage(chatId, text, keyboard);
        return sent != null ? sent.getMessageId() : null;
    }

    /*
     * Удаляет сообщение бота.
     *
     * Ошибку только логируем: сообщение могло быть уже удалено пользователем или
     * быть старше 48 часов (ограничение Telegram). Для диалога это не критично.
     */
    @Override
    public void deleteMessage(Long chatId, Integer messageId) {
        try {
            telegramApiExecutor.executeWithRetry(sender(),
                    s -> s.execute(new DeleteMessage(chatId.toString(), messageId)));
        } catch (TelegramApiException e) {
            log.error("Не удалось удалить сообщение chatId={} id={}: {}",
                    LogUtils.maskChatId(chatId), messageId, LogUtils.sanitize(e));
        }
    }

    /*
     * Общая отправка: собирает сообщение, вызывает API с ретраями и глотает ошибку.
     *
     * Возвращает Message, потому что некоторым сценариям нужен id
     * отправленного сообщения, а не только факт успеха.
     */
    private Message sendAndGetMessage(Long chatId,
                                      String text,
                                      ReplyKeyboard keyboard) {
        SendMessage message = buildMessage(chatId, text, keyboard);
        try {
            return telegramApiExecutor.executeWithRetry(sender(), s -> s.execute(message));
        } catch (TelegramApiException e) {
            log.error("Не удалось отправить сообщение chatId={}: {}",
                    LogUtils.maskChatId(chatId), LogUtils.sanitize(e));
            return null;
        }
    }

    /*
     * Собирает объект запроса Telegram.
     *
     * Клавиатура необязательна: null означает «без клавиатуры», и тогда
     * сообщение не перекрывает текущую клавиатуру чата.
     */
    private SendMessage buildMessage(Long chatId, String text, ReplyKeyboard keyboard) {
        SendMessage message = new SendMessage();
        message.setChatId(chatId);
        message.setText(text);
        if (keyboard != null) {
            message.setReplyMarkup(keyboard);
        }
        return message;
    }

    /*
     * Определяет, что пользователь заблокировал бота.
     *
     * Telegram отвечает кодом 403. Только этот код считается блокировкой:
     * 400 (например, «chat not found») и 429 (лимит) — не повод вычёркивать
     * человека из рассылки навсегда.
     */
    private boolean isBlocked(TelegramApiException e) {
        return e instanceof TelegramApiRequestException request
                && Integer.valueOf(403).equals(request.getErrorCode());
    }

    /*
     * Отвечает на callback, чтобы у кнопки перестал крутиться индикатор.
     *
     * Если ответ не дошёл, это не ошибка сценария: меню уже могло обновиться,
     * поэтому исключение не пробрасываем.
     */
    @Override
    public void answerCallback(String callbackQueryId, String text) {
        try {
            telegramApiExecutor.executeWithRetry(sender(), s -> s.execute(
                    new AnswerCallbackQuery(callbackQueryId, text, false, null, null)));
        } catch (TelegramApiException e) {
            log.error("Не удалось ответить на callback {}: {}",
                    callbackQueryId, LogUtils.sanitize(e));
        }
    }

    /*
     * Редактирует текст сообщения.
     *
     * Отдельно обрабатываем ответ «message is not modified»: Telegram считает это
     * ошибкой, если текст и клавиатура не изменились, но для нас это успех —
     * на экране уже то, что нужно. Иначе повторное нажатие той же кнопки
     * выглядело бы как сбой и показывало пользователю ошибку.
     */
    @Override
    public boolean editMessageText(Long chatId,
                                   Integer messageId,
                                   String text,
                                   InlineKeyboardMarkup keyboard) {
        EditMessageText editMessage = new EditMessageText();
        editMessage.setChatId(chatId);
        editMessage.setMessageId(messageId);
        editMessage.setText(text);
        editMessage.setReplyMarkup(keyboard);

        try {
            telegramApiExecutor.executeWithRetry(sender(), s -> s.execute(editMessage));
            return true;
        } catch (TelegramApiException e) {
            if (isMessageNotModified(e)) {
                log.debug("Сообщение chatId={} id={} не изменилось",
                        LogUtils.maskChatId(chatId), messageId);
                return true;
            }
            log.error("Не удалось отредактировать сообщение chatId={} id={}: {}",
                    LogUtils.maskChatId(chatId), messageId, LogUtils.sanitize(e));
            return false;
        }
    }

    /*
     * Обновляет только инлайн-клавиатуру под сообщением.
     *
     * Используется переключателями: текст остаётся прежним, меняется состояние
     * кнопки. «Не изменилось» здесь тоже считается успехом — по той же причине,
     * что и в #editMessageText.
     */
    @Override
    public boolean editMessageReplyMarkup(Long chatId,
                                          Integer messageId,
                                          InlineKeyboardMarkup keyboard) {
        EditMessageReplyMarkup editMarkup = new EditMessageReplyMarkup();
        editMarkup.setChatId(chatId);
        editMarkup.setMessageId(messageId);
        editMarkup.setReplyMarkup(keyboard);

        try {
            telegramApiExecutor.executeWithRetry(sender(), s -> s.execute(editMarkup));
            return true;
        } catch (TelegramApiException e) {
            if (isMessageNotModified(e)) {
                log.debug("Клавиатура chatId={} id={} не изменилась",
                        LogUtils.maskChatId(chatId), messageId);
                return true;
            }
            log.error("Не удалось обновить клавиатуру chatId={} id={}: {}",
                    LogUtils.maskChatId(chatId), messageId, LogUtils.sanitize(e));
            return false;
        }
    }

    /*
     * Проверяет ошибку «сообщение не изменилось».
     *
     * В Telegram Bot API нет отдельного кода для этой ситуации, поэтому приходится
     * смотреть текст ответа. Сравнение без учёта регистра: формулировка может
     * отличаться в разных версиях API.
     */
    private boolean isMessageNotModified(TelegramApiException e) {
        return e.getMessage() != null
                && e.getMessage().toLowerCase(Locale.ROOT).contains("message is not modified");
    }

    /*
     * Возвращает связанного отправителя.
     *
     * Если бот ещё не привязан, это ошибка конфигурации приложения, а не
     * пользователя: молча вернуть null значило бы потерять все сообщения
     * без следа. Поэтому бросаем IllegalStateException — пусть падает
     * громко и в логах будет видно причину.
     */
    private AbsSender sender() {
        AbsSender current = sender.get();
        if (current == null) {
            throw new IllegalStateException("Bot sender is not bound");
        }
        return current;
    }
}
