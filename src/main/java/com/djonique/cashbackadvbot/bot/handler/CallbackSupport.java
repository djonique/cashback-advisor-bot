package com.djonique.cashbackadvbot.bot.handler;

import com.djonique.cashbackadvbot.bot.BotMessages;
import com.djonique.cashbackadvbot.bot.BotSender;
import com.djonique.cashbackadvbot.bot.state.DialogState;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.service.UserService;
import com.djonique.cashbackadvbot.service.UserStateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.MaybeInaccessibleMessage;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;

import java.util.Set;

/*
 * Общие операции для обработки нажатий inline-кнопок.
 *
 * Callback отличается от обычного сообщения: у него нет текста, но есть
 * data, пользователь и (необязательно) сообщение, под которым находится
 * кнопка. Почти каждый хендлер начинает с одних и тех же шагов — найти чат,
 * поднять пользователя, проверить FSM, обновить сообщение. Они собраны здесь,
 * чтобы не дублировать тонкости Telegram в девяти классах.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CallbackSupport {

    private final UserService userService;
    private final UserStateService userStateService;
    private final BotSender botSender;

    /*
     * Находит или создаёт пользователя по нажатию кнопки.
     *
     * Роутер вызывает это один раз на callback, а дальше передаёт UserRef
     * в хендлер. Так на одно нажатие приходится один upsert, а не по одному
     * в каждом обработчике.
     *
     * Возвращает: снимок пользователя или null, если в update нет chatId
     */
    public UserRef resolveUser(CallbackQuery callbackQuery) {
        Long chatId = getChatId(callbackQuery);
        if (chatId == null) {
            log.warn("Нет chatId в callback: id={}", callbackQuery.getId());
            return null;
        }
        String username = callbackQuery.getFrom() != null
                ? callbackQuery.getFrom().getUserName()
                : null;
        return userService.findOrCreate(chatId, username);
    }

    /*
     * Достаёт chatId из callback.
     *
     * Сначала берём чат сообщения, под которым кнопка. Если сообщение недоступно
     * (например, слишком старое), откатываемся к id пользователя: в приватном
     * чате это тот же идентификатор. Без такого fallback часть старых кнопок
     * просто перестала бы работать.
     */
    public Long getChatId(CallbackQuery callbackQuery) {
        MaybeInaccessibleMessage message = callbackQuery.getMessage();
        if (message != null) {
            return message.getChatId();
        }
        return callbackQuery.getFrom() != null ? callbackQuery.getFrom().getId() : null;
    }

    /*
     * Проверяет, что нажатие допустимо в текущем состоянии FSM.
     *
     * Это защита от «старых» кнопок: пользователь мог нажать «Готово» в мастере,
     * а потом вернуться к сообщению с кнопками выбора банка. Без проверки такая
     * кнопка запустила бы сценарий с устаревшим контекстом и уронила бы его.
     *
     * Возвращает true, если обработку нужно прекратить: метод сам отвечает
     * на callback понятной подсказкой. Такой «инвертированный» контракт позволяет
     * хендлеру писать ранний return одной строкой.
     *
     * Параметр user: пользователь callback; null — уже ошибка
     * Параметр callbackQuery: нажатие (нужно, чтобы ответить Telegram)
     * Параметр allowedStates: состояния, в которых действие разрешено
     * Возвращает: true, если состояние не подходит и обработка остановлена
     */
    public boolean ensureState(UserRef user, CallbackQuery callbackQuery, DialogState... allowedStates) {
        if (user == null) {
            botSender.answerCallback(callbackQuery.getId(), BotMessages.USER_NOT_FOUND);
            return true;
        }
        DialogState current = userStateService.getState(user.id());
        if (!Set.of(allowedStates).contains(current)) {
            log.debug("Callback вне ожидаемого состояния: userId={}, current={}", user.id(), current);
            botSender.answerCallback(callbackQuery.getId(), "Сессия устарела, начните заново");
            return true;
        }
        return false;
    }

    /*
     * Разбирает числовой id из callback-данных.
     *
     * Callback-данные приходят из клиента, поэтому там может оказаться что угодно.
     * Возвращаем null вместо исключения: хендлер покажет «кнопка устарела»,
     * а не упадёт с 500.
     */
    public Long parseId(String rawId) {
        try {
            return Long.valueOf(rawId);
        } catch (NumberFormatException e) {
            log.warn("Некорректный идентификатор в callback: '{}'", rawId);
            return null;
        }
    }

    /*
     * Редактирует сообщение, а при невозможности (старое/недоступное) отправляет новое.
     *
     * Возвращает: true, если сообщение удалось изменить или отправить
     * Обновляет сообщение под кнопкой, а если не получается — отправляет новое.
     *
     * Fallback нужен из-за ограничений Telegram: сообщение может быть старше
     * 48 часов или уже удалено, и тогда редактирование невозможно. Пользователь
     * в любом случае должен увидеть следующий экран, поэтому отправляем его
     * отдельным сообщением.
     *
     * Возвращает: true, если экран показан хоть каким-то способом
     */
    public boolean editOrSend(CallbackQuery callbackQuery, String text, InlineKeyboardMarkup keyboard) {
        MaybeInaccessibleMessage message = callbackQuery.getMessage();
        if (message == null) {
            Long chatId = getChatId(callbackQuery);
            return chatId != null && botSender.send(chatId, text, keyboard);
        }
        if (botSender.editMessageText(message.getChatId(), message.getMessageId(), text, keyboard)) {
            return true;
        }
        return botSender.send(message.getChatId(), text, keyboard);
    }

    /*
     * Обновляет только клавиатуру сообщения под кнопкой.
     *
     * Используется при переключении категорий: текст остаётся прежним, меняются
     * галочки. Если сообщение недоступно, возвращаем false — вызывающий
     * хендлер сам решит, отправить экран заново или промолчать.
     */
    public boolean editMarkup(CallbackQuery callbackQuery, InlineKeyboardMarkup keyboard) {
        MaybeInaccessibleMessage message = callbackQuery.getMessage();
        return message != null
                && botSender.editMessageReplyMarkup(message.getChatId(), message.getMessageId(), keyboard);
    }
}
