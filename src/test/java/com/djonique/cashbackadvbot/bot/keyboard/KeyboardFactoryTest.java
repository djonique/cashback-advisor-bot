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
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/*
 * Тесты KeyboardFactory: состав и порядок кнопок.
 *
 * Клавиатура — это пользовательский контракт: тексты, callback'и и порядок
 * рядов. Тесты фиксируют его, чтобы перестановка строк в фабрике не сломала
 * привычную навигацию и не отправила пользователя не туда.
 */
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

    /*
     * «Все покупки» всегда первой, остальные — по алфавиту русской локали.
     * Иначе самая общая категория терялась бы среди «Аптек» и «Такси».
     */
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

    /*
     * Подпись кнопки «Мои настройки» содержит месяц пользователя, а не
     * фиксированную строку.
     */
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

    /*
     * Главное меню — фиксированный список из шести пунктов. Кнопка «Поделиться»
     * сюда не входит: она доступна отдельной командой /share.
     */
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

    /*
     * Текущая зона отмечается галочкой, а callback содержит IANA-идентификатор,
     * а не подпись города: подпись можно переименовать, id — нет.
     */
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

    /*
     * Кнопка «Поделиться» — URL-кнопка: у неё нет callback, а ссылка содержит
     * имя бота и закодированный текст приглашения.
     */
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

    /*
     * Находит текст кнопки по её callback-данным.
     *
     * Удобно для проверок, где важен один пункт, а не весь порядок рядов.
     */
    private String menuTextByCallback(InlineKeyboardMarkup markup, String callbackData) {
        return markup.getKeyboard().stream()
                .flatMap(List::stream)
                .filter(button -> callbackData.equals(button.getCallbackData()))
                .map(InlineKeyboardButton::getText)
                .findFirst()
                .orElseThrow();
    }
}
