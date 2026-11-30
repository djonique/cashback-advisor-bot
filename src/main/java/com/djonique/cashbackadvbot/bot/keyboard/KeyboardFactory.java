package com.djonique.cashbackadvbot.bot.keyboard;

import com.djonique.cashbackadvbot.bot.BotButtons;
import com.djonique.cashbackadvbot.bot.CallbackData;
import com.djonique.cashbackadvbot.bot.FixedDonation;
import com.djonique.cashbackadvbot.config.BotProperties;
import com.djonique.cashbackadvbot.dto.BankCategoryDto;
import com.djonique.cashbackadvbot.dto.BankDto;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.dto.ZoneOption;
import com.djonique.cashbackadvbot.service.TimeZoneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/*
 * Сборка inline-клавиатур для всех экранов бота.
 *
 * Клавиатура — это данные, а не логика: фабрика ничего не знает о состоянии
 * диалога и не ходит в БД. На вход приходят уже подготовленные DTO, на выходе —
 * InlineKeyboardMarkup для Telegram. Благодаря этому экраны можно
 * собирать в тестах и переиспользовать в разных сценариях.
 *
 * Внутри два вида кнопок: callback-кнопки (уходят боту) и URL-кнопки
 * (открывают ссылку в клиенте, до бота не доходят).
 */
@Component
@RequiredArgsConstructor
public class KeyboardFactory {

    private static final String SHARE_URL_TEMPLATE =
            "https://t.me/share/url?url=https://t.me/%s&text=%s";
    private static final String SHARE_INVITE_TEXT =
            "Попробуй этого бота для выбора кешбэка!";
    private static final String SHARE_BUTTON_TEXT = "Отправить друзьям";
    private static final String ALL_PURCHASES_SLUG = "all_purchases";
    private static final Set<String> ALL_PURCHASES_NAMES =
            Set.of("Все покупки", "На все покупки", "На все", "На всё");
    private static final String MY_SELECTIONS_PREFIX = "📋 Мои настройки на ";
    private final BotProperties botProperties;
    private final TimeZoneService timeZoneService;

    /*
     * Месяц в подписи кнопки считается в зоне пользователя: у Владивостока
     * 1-е число наступает на 7 часов раньше, чем у Москвы. Зона приходит
     * из UserRef, поэтому лишнего SELECT в app_user здесь нет.
     *
     * user == null возможен на самом первом /start, когда пользователь ещё не
     * прочитан: тогда берём fallback-зону, чтобы меню всё равно отрисовалось.
     */
    public InlineKeyboardMarkup getMainMenuKeyboard(UserRef user) {
        ZoneId zone = user == null
                ? TimeZoneService.FALLBACK_ZONE
                : timeZoneService.resolve(user.timeZone());
        String monthName = timeZoneService.monthName(timeZoneService.currentMonth(zone));
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(button("💳 " + BotButtons.CHOOSE_CARD, CallbackData.MENU_CHOOSE)))
                .keyboardRow(List.of(button(
                        MY_SELECTIONS_PREFIX + monthName, CallbackData.MENU_MY_SELECTIONS)))
                .keyboardRow(List.of(button("⚙️ " + BotButtons.SETUP, CallbackData.MENU_SETUP)))
                .keyboardRow(List.of(button("💎 " + BotButtons.NEW_CARD, CallbackData.MENU_NEW_CARD)))
                .keyboardRow(List.of(button("❤️ " + BotButtons.SUPPORT, CallbackData.MENU_SUPPORT)))
                .keyboardRow(List.of(button("🆘 " + BotButtons.HELP, CallbackData.MENU_HELP)))
                .build();
    }

    /*
     * Клавиатура команды /share: одна URL-кнопка, открывающая системный
     * диалог «Поделиться» Telegram. Из главного меню кнопка убрана.
     *
     * URL-кнопка не присылает callback: нажатие обрабатывает клиент Telegram,
     * поэтому в роутере для неё ничего нет.
     */
    public InlineKeyboardMarkup getShareKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(urlButton(buildShareUrl())))
                .build();
    }

    // Кнопка «Назад в меню» — общий возврат для большинства экранов.
    public InlineKeyboardMarkup getBackToMainKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(button("🔙 " + BotButtons.BACK_TO_MENU, CallbackData.MENU_MAIN)))
                .build();
    }

    // Меню разделов помощи.
    public InlineKeyboardMarkup getHelpMenuKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(button("❓ " + BotButtons.HELP_GENERAL, CallbackData.HELP_GENERAL)))
                .keyboardRow(List.of(button("⚙️ " + BotButtons.HELP_SETUP, CallbackData.HELP_SETUP)))
                .keyboardRow(List.of(button("🏪 " + BotButtons.HELP_STORE, CallbackData.HELP_STORE)))
                .keyboardRow(List.of(button("🗂 " + BotButtons.HELP_CATEGORY, CallbackData.HELP_CATEGORY)))
                .keyboardRow(List.of(button("🔢 " + BotButtons.HELP_MCC, CallbackData.HELP_MCC)))
                .keyboardRow(List.of(button("🔙 " + BotButtons.BACK_TO_MENU, CallbackData.MENU_MAIN)))
                .build();
    }

    // Возврат из раздела помощи в меню помощи.
    public InlineKeyboardMarkup getBackToHelpKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(button("🔙 " + BotButtons.BACK, CallbackData.MENU_HELP)))
                .build();
    }

    /*
     * Первый экран мастера: банки плюс переключатели настроек.
     *
     * Настройки уведомлений и часового пояса стоят здесь намеренно: банк и
     * категории выбираются часто, а эти параметры — редко, но искать их в
     * отдельном разделе неудобно.
     *
     * Параметр banks: банки в порядке отображения
     * Параметр notificationsEnabled: текущее состояние напоминаний
     * Параметр zoneLabel: подпись текущей зоны для кнопки
     */
    public InlineKeyboardMarkup getBankListKeyboard(List<BankDto> banks,
                                                    boolean notificationsEnabled,
                                                    String zoneLabel) {
        InlineKeyboardMarkup.InlineKeyboardMarkupBuilder builder = InlineKeyboardMarkup.builder();
        banks.forEach(bank -> builder.keyboardRow(
                List.of(button(bank.name(), CallbackData.SETUP_BANK_PREFIX + bank.id()))));
        builder.keyboardRow(List.of(button(notificationsLabel(notificationsEnabled),
                CallbackData.NOTIFY_TOGGLE)));
        builder.keyboardRow(List.of(button("🌍 " + BotButtons.TIMEZONE + ": " + zoneLabel,
                CallbackData.ZONE_MENU)));
        builder.keyboardRow(List.of(button("🔙 " + BotButtons.BACK_TO_MENU, CallbackData.MENU_MAIN)));
        return builder.build();
    }

    /*
     * Список часовых поясов по два в ряд.
     *
     * Текущая зона отмечается галочкой. Раскладка по два — компромисс: подписи
     * городов длинные, по три кнопки текст начал бы обрезаться.
     */
    public InlineKeyboardMarkup getTimeZoneKeyboard(List<ZoneOption> options, String currentIana) {
        InlineKeyboardMarkup.InlineKeyboardMarkupBuilder builder = InlineKeyboardMarkup.builder();
        for (int i = 0; i < options.size(); i += 2) {
            List<InlineKeyboardButton> row = new ArrayList<>(2);
            for (int j = i; j < Math.min(i + 2, options.size()); j++) {
                ZoneOption option = options.get(j);
                String text = (option.iana().equals(currentIana) ? "✅ " : "") + option.city();
                row.add(button(text, CallbackData.ZONE_SET_PREFIX + option.iana()));
            }
            builder.keyboardRow(row);
        }
        builder.keyboardRow(List.of(button("🔙 " + BotButtons.BACK, CallbackData.MENU_SETUP)));
        return builder.build();
    }

    // Подпись кнопки напоминаний в зависимости от состояния.
    private String notificationsLabel(boolean enabled) {
        return (enabled ? "🔔 " : "🔕 ") + BotButtons.NOTIFICATIONS + ": "
                + (enabled ? "включены" : "отключены");
    }

    /*
     * Клавиатура категорий банка с галочками выбранного.
     *
     * «Все покупки» всегда сверху, остальные — по алфавиту с учётом русской
     * локали. Последний ряд — «Готово» и «Назад».
     */
    public InlineKeyboardMarkup getCategoryKeyboard(List<BankCategoryDto> categories, Set<Long> selectedIds) {
        InlineKeyboardMarkup.InlineKeyboardMarkupBuilder builder = InlineKeyboardMarkup.builder();
        Collator collator = Collator.getInstance(Locale.of("ru", "RU"));
        // «Все покупки» всегда первой, остальные — по алфавиту локальных названий.
        Comparator<BankCategoryDto> order = Comparator
                .comparing((BankCategoryDto bankCategory) -> !isAllPurchases(bankCategory))
                .thenComparing(BankCategoryDto::displayName, collator);
        categories.stream()
                .sorted(order)
                .forEach(bankCategory -> {
                    Long categoryId = bankCategory.id();
                    boolean selected = selectedIds != null && selectedIds.contains(categoryId);
                    String text = (selected ? "✅ " : "⬜ ") + bankCategory.displayName();
                    builder.keyboardRow(List.of(button(text, CallbackData.SETUP_TOGGLE_PREFIX + categoryId)));
                });
        builder.keyboardRow(List.of(
                button("✅ " + BotButtons.DONE, CallbackData.SETUP_DONE),
                button("🔙 " + BotButtons.BACK, CallbackData.MENU_SETUP)));
        return builder.build();
    }

    /*
     * Меню доната: звёзды, фиксированные суммы и произвольная сумма.
     *
     * Фиксированные варианты строятся из FixedDonation, поэтому новая
     * сумма добавляется в одном месте — в enum.
     */
    public InlineKeyboardMarkup getDonationMenuKeyboard() {
        InlineKeyboardMarkup.InlineKeyboardMarkupBuilder builder = InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(button("⭐ " + BotButtons.DONATE_STARS, CallbackData.DONATE_STARS)));
        for (FixedDonation donation : FixedDonation.values()) {
            builder.keyboardRow(List.of(button(donation.getLabel(), donation.getCallbackData())));
        }
        return builder
                .keyboardRow(List.of(button("💰 " + BotButtons.DONATE_CUSTOM,
                        CallbackData.SUPPORT_CUSTOM)))
                .keyboardRow(List.of(button("🔙 " + BotButtons.BACK_TO_MENU, CallbackData.MENU_MAIN)))
                .build();
    }

    /*
     * Выбор количества звёзд.
     *
     * Суммы должны совпадать с белым списком в DonationHandler: кнопка
     * не должна предлагать то, что обработчик отклонит.
     */
    public InlineKeyboardMarkup getStarsMenuKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(
                        button("1 ⭐️", CallbackData.DONATE_STAR_PREFIX + 1),
                        button("5 ⭐️", CallbackData.DONATE_STAR_PREFIX + 5),
                        button("10 ⭐️", CallbackData.DONATE_STAR_PREFIX + 10)))
                .keyboardRow(List.of(
                        button("25 ⭐️", CallbackData.DONATE_STAR_PREFIX + 25),
                        button("50 ⭐️", CallbackData.DONATE_STAR_PREFIX + 50),
                        button("100 ⭐️", CallbackData.DONATE_STAR_PREFIX + 100)))
                .keyboardRow(List.of(button("🔙 " + BotButtons.BACK, CallbackData.MENU_SUPPORT)))
                .build();
    }

    /*
     * Меню банков для оформления новой карты.
     *
     * Ключи в callback (tbank, alfa, ...) латинские и короткие:
     * Telegram ограничивает callback-данные 64 байтами.
     */
    public InlineKeyboardMarkup getNewCardMenuKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(
                        button("Т-Банк", CallbackData.NEW_CARD_PREFIX + "tbank"),
                        button("Альфа-Банк", CallbackData.NEW_CARD_PREFIX + "alfa"),
                        button("ВТБ", CallbackData.NEW_CARD_PREFIX + "vtb")))
                .keyboardRow(List.of(
                        button("Ozon Банк", CallbackData.NEW_CARD_PREFIX + "ozon"),
                        button("Яндекс Банк", CallbackData.NEW_CARD_PREFIX + "yandex"),
                        button("WB Банк", CallbackData.NEW_CARD_PREFIX + "wb")))
                .keyboardRow(List.of(button("🔙 " + BotButtons.BACK_TO_MENU, CallbackData.MENU_MAIN)))
                .build();
    }

    // Возврат из реферальной ссылки в меню банков.
    public InlineKeyboardMarkup getBackToNewCardMenuKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(button("🔙 " + BotButtons.BACK, CallbackData.MENU_NEW_CARD)))
                .build();
    }

    // Кнопка под ежемесячным напоминанием: ведёт сразу в настройку кешбэка.
    public InlineKeyboardMarkup getMonthlyNotificationKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(button("⚙️ " + BotButtons.SETUP, CallbackData.MENU_SETUP)))
                .build();
    }

    // Возврат из ввода запроса к меню способов поиска.
    public InlineKeyboardMarkup getBackToCardMenuKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(button("🔙 " + BotButtons.BACK, CallbackData.CARD_MENU)))
                .build();
    }

    // Меню способов поиска карты: магазин, категория, MCC.
    public InlineKeyboardMarkup getCardSearchMenuKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(button("🏪 " + BotButtons.CARD_BY_STORE, CallbackData.CARD_BY_STORE)))
                .keyboardRow(List.of(button("🗂 " + BotButtons.CARD_BY_CATEGORY, CallbackData.CARD_BY_CATEGORY)))
                .keyboardRow(List.of(button("🔢 " + BotButtons.CARD_BY_MCC, CallbackData.CARD_BY_MCC)))
                .keyboardRow(List.of(button("🔙 " + BotButtons.BACK_TO_MENU, CallbackData.MENU_MAIN)))
                .build();
    }

    /*
     * Определяет категорию «Все покупки» по slug или одному из названий.
     *
     * Названия проверяются тоже: в разных банках категория называется по-разному,
     * а slug в старых данных мог быть не заполнен. Нужно только для порядка
     * вывода, поэтому ложное срабатывание не влияет на расчёты.
     */
    private boolean isAllPurchases(BankCategoryDto bankCategory) {
        return ALL_PURCHASES_SLUG.equals(bankCategory.slug())
                || ALL_PURCHASES_NAMES.contains(bankCategory.displayName());
    }

    // Создаёт callback-кнопку.
    private InlineKeyboardButton button(String text, String callbackData) {
        return InlineKeyboardButton.builder()
                .text(text)
                .callbackData(callbackData)
                .build();
    }

    // Создаёт URL-кнопку (открывает ссылку, callback не приходит).
    private InlineKeyboardButton urlButton(String url) {
        return InlineKeyboardButton.builder()
                .text(KeyboardFactory.SHARE_BUTTON_TEXT)
                .url(url)
                .build();
    }

    /*
     * Собирает ссылку «Поделиться» с приглашением.
     *
     * Текст кодируется через URLEncoder: в нём есть пробелы и кириллица,
     * которые нельзя вставлять в query-параметр как есть.
     */
    private String buildShareUrl() {
        return String.format(
                SHARE_URL_TEMPLATE,
                botProperties.getBotUsername(),
                URLEncoder.encode(SHARE_INVITE_TEXT, StandardCharsets.UTF_8));
    }
}
