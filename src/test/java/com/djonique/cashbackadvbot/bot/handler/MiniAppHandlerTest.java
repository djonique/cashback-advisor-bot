package com.djonique.cashbackadvbot.bot.handler;

import com.djonique.cashbackadvbot.bot.BotSender;
import com.djonique.cashbackadvbot.bot.keyboard.KeyboardFactory;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.dto.ZoneOption;
import com.djonique.cashbackadvbot.service.TimeZoneService;
import com.djonique.cashbackadvbot.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.webapp.WebAppData;

import java.time.ZoneId;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MiniAppHandlerTest {

    private static final Long CHAT_ID = 100L;
    private static final Long USER_ID = 1L;

    @Mock
    private UserService userService;

    @Mock
    private TimeZoneService timeZoneService;

    @Mock
    private KeyboardFactory keyboardFactory;

    @Mock
    private BotSender botSender;

    @InjectMocks
    private MiniAppHandler miniAppHandler;

    @Test
    void shouldSaveZoneFromMiniAppData() {
        Message message = messageWithData("tz:Asia/Vladivostok");
        when(userService.findOrCreate(CHAT_ID, "djoni")).thenReturn(new UserRef(USER_ID, CHAT_ID, "Europe/Moscow", true));
        when(timeZoneService.zoneLabel("Asia/Vladivostok")).thenReturn("Владивосток");
        InlineKeyboardMarkup keyboard = mock(InlineKeyboardMarkup.class);
        when(keyboardFactory.getZoneSavedKeyboard()).thenReturn(keyboard);

        miniAppHandler.handleWebAppData(message);

        verify(timeZoneService).setZone(USER_ID, "Asia/Vladivostok");
        verify(botSender).send(eq(CHAT_ID), contains("Владивосток"), eq(keyboard));
    }

    /*
     * Страницу могут обновить раньше бота: зону без префикса тоже принимаем.
     */
    @Test
    void shouldAcceptZoneWithoutPrefix() {
        Message message = messageWithData("Europe/Moscow");
        when(userService.findOrCreate(CHAT_ID, "djoni")).thenReturn(new UserRef(USER_ID, CHAT_ID, "Europe/Moscow", false));
        when(timeZoneService.zoneLabel("Europe/Moscow")).thenReturn("Москва");
        InlineKeyboardMarkup keyboard = mock(InlineKeyboardMarkup.class);
        when(keyboardFactory.getZoneSavedKeyboard()).thenReturn(keyboard);

        miniAppHandler.handleWebAppData(message);

        verify(timeZoneService).setZone(USER_ID, "Europe/Moscow");
        verify(botSender).send(eq(CHAT_ID), contains("Напоминания отключены"), eq(keyboard));
    }

    @Test
    void shouldOfferCityButtons_whenZoneIsInvalid() {
        Message message = messageWithData("tz:Nowhere/Land");
        when(userService.findOrCreate(CHAT_ID, "djoni")).thenReturn(new UserRef(USER_ID, CHAT_ID, "Europe/Moscow", true));
        when(timeZoneService.options()).thenReturn(
                List.of(new ZoneOption("Europe/Moscow", "Москва")));
        when(timeZoneService.resolve("Europe/Moscow")).thenReturn(ZoneId.of("Europe/Moscow"));
        InlineKeyboardMarkup keyboard = mock(InlineKeyboardMarkup.class);
        when(keyboardFactory.getTimeZoneKeyboard(List.of(new ZoneOption("Europe/Moscow", "Москва")),
                "Europe/Moscow")).thenReturn(keyboard);

        miniAppHandler.handleWebAppData(message);

        verify(timeZoneService, never()).setZone(anyLong(), anyString());
        verify(botSender).send(eq(CHAT_ID), contains("Не удалось определить"), eq(keyboard));
    }

    @Test
    void shouldIgnoreMessageWithoutWebAppData() {
        Message message = mock(Message.class);
        when(message.getWebAppData()).thenReturn(null);

        miniAppHandler.handleWebAppData(message);

        verifyNoInteractions(userService, timeZoneService, keyboardFactory, botSender);
    }

    private Message messageWithData(String data) {
        Message message = mock(Message.class);
        WebAppData webAppData = mock(WebAppData.class);
        User from = mock(User.class);
        when(message.getChatId()).thenReturn(CHAT_ID);
        when(message.getFrom()).thenReturn(from);
        when(from.getUserName()).thenReturn("djoni");
        when(message.getWebAppData()).thenReturn(webAppData);
        when(webAppData.getData()).thenReturn(data);
        return message;
    }
}
