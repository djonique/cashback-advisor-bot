package com.djonique.cashbackadvbot.bot.handler;

import com.djonique.cashbackadvbot.bot.BotSender;
import com.djonique.cashbackadvbot.bot.CallbackData;
import com.djonique.cashbackadvbot.bot.keyboard.KeyboardFactory;
import com.djonique.cashbackadvbot.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MenuHandlerTest {

    private static final String CALLBACK_ERROR_TEXT = "Произошла ошибка, попробуйте позже";

    @Mock
    private UserService userService;

    @Mock
    private BotSender botSender;

    @Mock
    private CallbackSupport callbackSupport;

    @Mock
    private KeyboardFactory keyboardFactory;

    @Mock
    private HelpHandler helpHandler;

    @Mock
    private DonationHandler donationHandler;

    @Mock
    private NewCardHandler newCardHandler;

    @Mock
    private MySelectionsHandler mySelectionsHandler;

    @Mock
    private CardSearchHandler cardSearchHandler;

    @Mock
    private SetupHandler setupHandler;

    @Mock
    private SettingsHandler settingsHandler;

    @InjectMocks
    private MenuHandler menuHandler;

    /*
     * Регрессия: при падении хендлера callback всё равно должен быть закрыт,
     * иначе у пользователя висит «крутилка» на кнопке.
     */
    @Test
    void shouldAnswerCallback_whenHandlerThrows() {
        CallbackQuery query = callbackQuery("cb-1", CallbackData.MENU_MAIN);
        when(callbackSupport.resolveUser(query)).thenReturn(null);
        doThrow(new RuntimeException("boom")).when(callbackSupport)
                .editOrSend(eq(query), anyString(), nullable(InlineKeyboardMarkup.class));

        menuHandler.handleCallback(query);

        verify(botSender).answerCallback("cb-1", CALLBACK_ERROR_TEXT);
    }

    @Test
    void shouldNotAnswerWithErrorText_whenHandlerSucceeds() {
        CallbackQuery query = callbackQuery("cb-2", CallbackData.MENU_MAIN);
        when(callbackSupport.resolveUser(query)).thenReturn(null);
        when(callbackSupport.editOrSend(eq(query), anyString(), nullable(InlineKeyboardMarkup.class))).thenReturn(true);

        menuHandler.handleCallback(query);

        verify(botSender, never()).answerCallback(eq("cb-2"), anyString());
    }

    @Test
    void shouldAnswerWithInvalidRequest_whenCallbackHasNoData() {
        CallbackQuery query = callbackQuery("cb-3", null);

        menuHandler.handleCallback(query);

        verify(botSender).answerCallback("cb-3", "Некорректный запрос");
    }

    /*
     * Напоминания и часовой пояс меняются внутри мастера настройки, поэтому
     * роутер не должен сбрасывать его состояние: иначе выбор категорий
     * потеряется при простом переключении уведомлений.
     */
    @Test
    void shouldKeepSetupState_whenNotificationTogglePressed() {
        CallbackQuery query = callbackQuery("cb-4", CallbackData.NOTIFY_TOGGLE);

        menuHandler.handleCallback(query);

        verify(settingsHandler).toggleNotifications(query, null);
        verify(donationHandler, never()).clearStateAndDeletePrompt(any(), any());
        verify(botSender, never()).answerCallback(anyString(), anyString());
    }

    @Test
    void shouldRouteZoneSelectionToSettingsHandler() {
        String data = CallbackData.ZONE_SET_PREFIX + "Asia/Vladivostok";
        CallbackQuery query = callbackQuery("cb-5", data);

        menuHandler.handleCallback(query);

        verify(settingsHandler).selectTimeZone(data, query, null);
        verify(donationHandler, never()).clearStateAndDeletePrompt(any(), any());
    }

    private CallbackQuery callbackQuery(String id, String data) {
        CallbackQuery query = mock(CallbackQuery.class);
        // Не каждый сценарий читает id/data: успешный путь не логирует id.
        lenient().when(query.getId()).thenReturn(id);
        if (data != null) {
            lenient().when(query.getData()).thenReturn(data);
        }
        return query;
    }
}
