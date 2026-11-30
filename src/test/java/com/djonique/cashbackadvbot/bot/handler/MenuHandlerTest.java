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

/*
 * Тесты MenuHandler: маршрутизация callback'ов и контракт ответа Telegram.
 *
 * Роутер — единственное место, где обрабатываются все нажатия, поэтому его
 * ошибка ломает сразу все экраны. Здесь проверяются две вещи:
 *
 * - callback закрывается всегда, даже если внутри всё упало;
 * - настройки мастера не сбрасываются при нажатии кнопок, которые к нему
 *       относятся.
 */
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
     *
     * Проверяется и то, что пользователь видит внятную ошибку, а не тишину.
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

    /*
     * Успешная обработка не должна показывать пользователю ошибку: ответ на
     * callback уже отправлен внутри хендлера, повторять его не нужно.
     */
    @Test
    void shouldNotAnswerWithErrorText_whenHandlerSucceeds() {
        CallbackQuery query = callbackQuery("cb-2", CallbackData.MENU_MAIN);
        when(callbackSupport.resolveUser(query)).thenReturn(null);
        when(callbackSupport.editOrSend(eq(query), anyString(), nullable(InlineKeyboardMarkup.class))).thenReturn(true);

        menuHandler.handleCallback(query);

        verify(botSender, never()).answerCallback(eq("cb-2"), anyString());
    }

    /*
     * Callback без data — это не наш сценарий (например, кнопка другого
     * типа). Отвечаем «некорректный запрос» и не пытаемся маршрутизировать.
     */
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

    /*
     * Выбор часового пояса — тоже часть мастера, поэтому нажатие уходит в
     * SettingsHandler без сброса состояния.
     */
    @Test
    void shouldRouteZoneSelectionToSettingsHandler() {
        String data = CallbackData.ZONE_SET_PREFIX + "Asia/Vladivostok";
        CallbackQuery query = callbackQuery("cb-5", data);

        menuHandler.handleCallback(query);

        verify(settingsHandler).selectTimeZone(data, query, null);
        verify(donationHandler, never()).clearStateAndDeletePrompt(any(), any());
    }

    /*
     * Собирает мок callback с ленивыми ответами на getId/getData.
     * lenient() нужен, потому что успешный путь не всегда читает id.
     */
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
