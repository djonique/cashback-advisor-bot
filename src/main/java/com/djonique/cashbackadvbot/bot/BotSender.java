package com.djonique.cashbackadvbot.bot;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboard;

/*
 * Абстракция над отправкой сообщений в Telegram.
 *
 * Зачем интерфейс: сервисы и хендлеры не должны зависеть от конкретного
 * TelegramMessageSender и тем более от AbsSender. Благодаря этому
 * в тестах достаточно Mockito-мока, а не поднятия Telegram-клиента.
 *
 * Все методы «тихие»: ошибки Telegram логируются внутри реализации и не летят
 * исключением в бизнес-код. Исключение здесь означало бы, что неудачная отправка
 * сообщения может откатить уже сохранённые настройки пользователя.
 */
public interface BotSender {

    /*
     * Отправляет сообщение и сообщает только факт успеха.
     *
     * Подходит для обычных ответов, где не важно, почему отправка не удалась.
     *
     * Возвращает: true, если Telegram принял сообщение
     */
    boolean send(Long chatId, String text, ReplyKeyboard keyboard);

    /*
     * Вариант send для рассылки: позволяет отличить блокировку бота (403)
     * от временной ошибки. Реализация по умолчанию подходит любым
     * декораторам, которым код ошибки не нужен.
     *
     * Зачем default-метод: интерфейс используется и в тестах, и в потенциальных
     * декораторах. Им не обязательно знать про 403 — достаточно «отправлено/нет».
     */
    default SendOutcome sendOutcome(Long chatId, String text, ReplyKeyboard keyboard) {
        return send(chatId, text, keyboard) ? SendOutcome.SENT : SendOutcome.FAILED;
    }

    /*
     * Отправляет сообщение и возвращает его id.
     *
     * id нужен, чтобы потом удалить или отредактировать именно это сообщение —
     * например, убрать подсказку «введите сумму» после отправки счёта.
     *
     * Возвращает: id сообщения или null, если отправка не удалась
     */
    Integer sendWithMessageId(Long chatId, String text, ReplyKeyboard keyboard);

    /*
     * Удаляет сообщение бота.
     *
     * Telegram не позволяет удалять чужие сообщения, поэтому вызывать можно только
     * для своих. Ошибка удаления не критична и не пробрасывается.
     */
    void deleteMessage(Long chatId, Integer messageId);

    /*
     * Отвечает на нажатие inline-кнопки.
     *
     * Это не сообщение в чат, а «часики» и всплывающая подсказка у кнопки.
     * Telegram требует ответить на каждый callback, иначе кнопка долго крутится.
     *
     * Параметр callbackQueryId: id нажатия из update
     * Параметр text: текст всплывающей подсказки; null — без подсказки
     */
    void answerCallback(String callbackQueryId, String text);

    /*
     * Меняет текст уже отправленного сообщения.
     *
     * Основной способ навигации по меню: вместо «отправить новое сообщение»
     * редактируем текущее, чтобы чат не засорялся историей экранов.
     *
     * Возвращает: true, если текст обновлён (включая случай «уже такой же»)
     */
    boolean editMessageText(Long chatId, Integer messageId, String text, InlineKeyboardMarkup keyboard);

    /*
     * Меняет только inline-клавиатуру, оставляя текст прежним.
     *
     * Нужно для переключателей (например, «Напоминания: вкл/выкл»): текст тот же,
     * а состояние кнопки изменилось.
     *
     * Возвращает: true, если клавиатура обновлена
     */
    boolean editMessageReplyMarkup(Long chatId, Integer messageId, InlineKeyboardMarkup keyboard);
}
