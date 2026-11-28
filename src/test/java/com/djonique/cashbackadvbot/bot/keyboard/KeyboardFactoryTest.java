package com.djonique.cashbackadvbot.bot.keyboard;

import com.djonique.cashbackadvbot.bot.BotButtons;
import com.djonique.cashbackadvbot.bot.CallbackData;
import com.djonique.cashbackadvbot.config.BotProperties;
import com.djonique.cashbackadvbot.dto.BankCategoryDto;
import com.djonique.cashbackadvbot.dto.BankDto;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.dto.ZoneOption;
import com.djonique.cashbackadvbot.repository.AppUserRepository;
import com.djonique.cashbackadvbot.service.TimeZoneService;
import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardButton;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class KeyboardFactoryTest {

    private static final long USER_ID = 1L;
    private static final UserRef USER =
            new UserRef(USER_ID, 100L, "Europe/Moscow", true);
    // Середина ноября: граница месяца не влияет на ожидаемый месяц.
    private static final Instant NOW = Instant.parse("2026-11-15T00:00:00Z");

    private final BotProperties botProperties = new BotProperties();
    private final AppUserRepository appUserRepository = mock(AppUserRepository.class);
    private final TimeZoneService timeZoneService = new TimeZoneService(
            appUserRepository, Clock.fixed(NOW, ZoneId.of("Europe/Moscow")));
    private final KeyboardFactory keyboardFactory = new KeyboardFactory(botProperties, timeZoneService);

    @Test
    void shouldPutAllPurchasesFirstAndSortOthersAlphabetically() {
        List<BankCategoryDto> categories = List.of(
                new BankCategoryDto(1L, "supermarkets", "Супермаркеты"),
                new BankCategoryDto(2L, "all_purchases", "Все покупки"),
                new BankCategoryDto(3L, "taxi", "Такси"),
                new BankCategoryDto(4L, "pharmacies", "Аптеки"));

        InlineKeyboardMarkup markup = keyboardFactory.getCategoryKeyboard(categories, Set.of());

        assertThat(markup.getKeyboard())
                .extracting(row -> row.getFirst().getText())
                .startsWith("⬜ Все покупки", "⬜ Аптеки", "⬜ Супермаркеты", "⬜ Такси");
    }

    @Test
    void shouldAddMySelectionsButtonWithCurrentRussianMonth() {
        InlineKeyboardMarkup markup = keyboardFactory.getMainMenuKeyboard(USER);

        assertThat(markup.getKeyboard().stream()
                .flatMap(List::stream)
                .filter(button -> CallbackData.MENU_MY_SELECTIONS.equals(button.getCallbackData())))
                .singleElement()
                .extracting(InlineKeyboardButton::getText)
                .isEqualTo("📋 Мои настройки на ноябрь");
    }

    /*
     * Регрессия на разные полуночи: в 02:00 по Владивостоку уже 1 декабря,
     * а по Москве ещё 30 ноября. Кнопка обязана показывать месяц пользователя,
     * иначе он увидит «ноябрь», а настройки сохранятся в «декабрь».
     */
    @Test
    void shouldUseUserZoneForMonthLabel() {
        Instant vladivostokFirstOfDecember = Instant.parse("2026-11-30T16:00:00Z");
        KeyboardFactory factory = new KeyboardFactory(botProperties, new TimeZoneService(
                appUserRepository, Clock.fixed(vladivostokFirstOfDecember, ZoneId.of("UTC"))));

        InlineKeyboardMarkup markup = factory.getMainMenuKeyboard(
                new UserRef(7L, 100L, "Asia/Vladivostok", true));

        assertThat(menuTextByCallback(markup, CallbackData.MENU_MY_SELECTIONS))
                .isEqualTo("📋 Мои настройки на декабрь");
    }

    @Test
    void shouldBuildMainMenuWithoutShareButtonInFixedOrder() {
        List<List<InlineKeyboardButton>> rows =
                keyboardFactory.getMainMenuKeyboard(USER).getKeyboard();

        assertThat(rows)
                .extracting(row -> row.getFirst().getText())
                .containsExactly(
                        "💳 " + BotButtons.CHOOSE_CARD,
                        "📋 Мои настройки на ноябрь",
                        "⚙️ " + BotButtons.SETUP,
                        "💎 " + BotButtons.NEW_CARD,
                        "❤️ " + BotButtons.SUPPORT,
                        "🆘 " + BotButtons.HELP);

        assertThat(rows)
                .extracting(row -> row.getFirst().getCallbackData())
                .containsExactly(
                        CallbackData.MENU_CHOOSE,
                        CallbackData.MENU_MY_SELECTIONS,
                        CallbackData.MENU_SETUP,
                        CallbackData.MENU_NEW_CARD,
                        CallbackData.MENU_SUPPORT,
                        CallbackData.MENU_HELP);
    }

    /*
     * Напоминания и часовой пояс живут на первом экране мастера настройки,
     * а не отдельным пунктом главного меню.
     */
    @Test
    void shouldPutNotificationAndZoneSettingsOnSetupScreen() {
        InlineKeyboardMarkup markup = keyboardFactory.getBankListKeyboard(
                List.of(new BankDto(1L, "Тестовый банк")), false, "Владивосток");

        assertThat(menuTextByCallback(markup, CallbackData.NOTIFY_TOGGLE))
                .isEqualTo("🔕 " + BotButtons.NOTIFICATIONS + ": отключены");
        assertThat(menuTextByCallback(markup, CallbackData.ZONE_MENU))
                .isEqualTo("🌍 " + BotButtons.TIMEZONE + ": Владивосток");
    }

    @Test
    void shouldMarkCurrentZoneInTimeZoneKeyboard() {
        List<ZoneOption> options = List.of(
                new ZoneOption("Europe/Moscow", "Москва"),
                new ZoneOption("Asia/Vladivostok", "Владивосток"));

        InlineKeyboardMarkup markup = keyboardFactory.getTimeZoneKeyboard(options, "Asia/Vladivostok");

        assertThat(markup.getKeyboard().stream().flatMap(List::stream))
                .extracting(InlineKeyboardButton::getText)
                .containsExactly("Москва", "✅ Владивосток", "🔙 " + BotButtons.BACK);
        assertThat(markup.getKeyboard().stream().flatMap(List::stream))
                .extracting(InlineKeyboardButton::getCallbackData)
                .containsExactly(
                        CallbackData.ZONE_SET_PREFIX + "Europe/Moscow",
                        CallbackData.ZONE_SET_PREFIX + "Asia/Vladivostok",
                        CallbackData.MENU_SETUP);
    }

    @Test
    void shouldAddMiniAppCallbackButton_whenHttpsUrlConfigured() {
        botProperties.setMiniAppUrl("https://example.com/mini-app/");

        InlineKeyboardMarkup markup = keyboardFactory.getTimeZoneKeyboard(
                List.of(new ZoneOption("Europe/Moscow", "Москва")), "Europe/Moscow");

        InlineKeyboardButton button = markup.getKeyboard().getFirst().getFirst();
        assertThat(button.getText()).isEqualTo("📍 Определить автоматически");
        assertThat(button.getCallbackData()).isEqualTo(CallbackData.ZONE_AUTO);
        /*
         * Inline-кнопка не может отправить web_app_data: Telegram доставляет
         * его только для KeyboardButton.web_app (reply-клавиатура ниже).
         */
        assertThat(button.getWebApp()).isNull();
    }

    @Test
    void shouldBuildWebAppReplyKeyboard_whenHttpsUrlConfigured() {
        botProperties.setMiniAppUrl("https://example.com/mini-app/");

        ReplyKeyboardMarkup markup = keyboardFactory.getMiniAppReplyKeyboard();

        KeyboardButton button = markup.getKeyboard().getFirst().getFirst();
        assertThat(button.getText()).isEqualTo("📍 Определить автоматически");
        assertThat(button.getWebApp()).isNotNull();
        assertThat(button.getWebApp().getUrl()).isEqualTo("https://example.com/mini-app/");
        assertThat(markup.getResizeKeyboard()).isTrue();
        /*
         * Клавиатура не one-time: иначе после первого нажатия Telegram её
         * прячет, и следующее сообщение с кнопкой уже не показывает её.
         */
        assertThat(markup.getOneTimeKeyboard()).isNull();
    }

    @Test
    void shouldNotBuildWebAppReplyKeyboard_whenUrlIsNotHttps() {
        botProperties.setMiniAppUrl("http://example.com/mini-app/");

        assertThat(keyboardFactory.getMiniAppReplyKeyboard()).isNull();
    }

    @Test
    void shouldHideMiniAppButton_whenUrlIsNotHttps() {
        botProperties.setMiniAppUrl("http://example.com/mini-app/");

        InlineKeyboardMarkup markup = keyboardFactory.getTimeZoneKeyboard(
                List.of(new ZoneOption("Europe/Moscow", "Москва")), "Europe/Moscow");

        assertThat(markup.getKeyboard().stream().flatMap(List::stream))
                .extracting(InlineKeyboardButton::getText)
                .doesNotContain("📍 Определить автоматически");
        assertThat(markup.getKeyboard().getFirst().getFirst().getWebApp()).isNull();
    }

    @Test
    void shouldBuildShareKeyboardWithUrlButton() {
        botProperties.setBotUsername("TestCashbackBot");

        InlineKeyboardButton button = keyboardFactory.getShareKeyboard()
                .getKeyboard().getFirst().getFirst();

        assertThat(button.getText()).isEqualTo("Отправить друзьям");
        assertThat(button.getCallbackData()).isNull();
        assertThat(button.getUrl())
                .isEqualTo("https://t.me/share/url?url=https://t.me/TestCashbackBot&text="
                        + URLEncoder.encode("Попробуй этого бота для выбора кешбэка!",
                                StandardCharsets.UTF_8));
    }

    private String menuTextByCallback(InlineKeyboardMarkup markup, String callbackData) {
        return markup.getKeyboard().stream()
                .flatMap(List::stream)
                .filter(button -> callbackData.equals(button.getCallbackData()))
                .map(InlineKeyboardButton::getText)
                .findFirst()
                .orElseThrow();
    }
}
