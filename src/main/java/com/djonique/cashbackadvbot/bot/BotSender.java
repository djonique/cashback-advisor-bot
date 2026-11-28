package com.djonique.cashbackadvbot.bot;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboard;

public interface BotSender {

    /*
     * ReplyKeyboard, а не InlineKeyboardMarkup: Mini App можно запустить
     * только кнопкой reply-клавиатуры, иначе Telegram не доставит web_app_data.
     */
    boolean send(Long chatId, String text, ReplyKeyboard keyboard);

    /*
     * Вариант send для рассылки: позволяет отличить блокировку бота (403)
     * от временной ошибки. Реализация по умолчанию подходит любым
     * декораторам, которым код ошибки не нужен.
     */
    default SendOutcome sendOutcome(Long chatId, String text, ReplyKeyboard keyboard) {
        return send(chatId, text, keyboard) ? SendOutcome.SENT : SendOutcome.FAILED;
    }

    Integer sendWithMessageId(Long chatId, String text, ReplyKeyboard keyboard);

    void deleteMessage(Long chatId, Integer messageId);

    void answerCallback(String callbackQueryId, String text);

    boolean editMessageText(Long chatId, Integer messageId, String text, InlineKeyboardMarkup keyboard);

    boolean editMessageReplyMarkup(Long chatId, Integer messageId, InlineKeyboardMarkup keyboard);
}
