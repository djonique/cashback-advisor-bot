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
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;
import org.telegram.telegrambots.meta.api.objects.webapp.WebAppInfo;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class KeyboardFactory {

    private static final String SHARE_URL_TEMPLATE =
            "https://t.me/share/url?url=https://t.me/%s&text=%s";
    private static final String SHARE_INVITE_TEXT =
            "Попробуй этого бота для выбора кешбэка!";
    private static final String SHARE_BUTTON_TEXT = "Отправить друзьям";
    private static final String MINI_APP_BUTTON_TEXT = "📍 Определить автоматически";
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
     */
    public InlineKeyboardMarkup getShareKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(urlButton(SHARE_BUTTON_TEXT, buildShareUrl())))
                .build();
    }

    public InlineKeyboardMarkup getBackToMainKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(button("🔙 " + BotButtons.BACK_TO_MENU, CallbackData.MENU_MAIN)))
                .build();
    }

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

    public InlineKeyboardMarkup getBackToHelpKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(button("🔙 " + BotButtons.BACK, CallbackData.MENU_HELP)))
                .build();
    }

    public InlineKeyboardMarkup getBankListKeyboard(List<BankDto> banks,
                                                    boolean notificationsEnabled,
                                                    String zoneLabel) {
        InlineKeyboardMarkup.InlineKeyboardMarkupBuilder builder = InlineKeyboardMarkup.builder();
        banks.forEach(bank -> builder.keyboardRow(
                List.of(button(bank.name(), CallbackData.SETUP_BANK_PREFIX + bank.id()))));
        // Настройки уведомлений живут на первом экране мастера: банк и категории
        // выбираются часто, а часовой пояс и напоминания — редко, но искать
        // их в отдельном разделе неудобно.
        builder.keyboardRow(List.of(button(notificationsLabel(notificationsEnabled),
                CallbackData.NOTIFY_TOGGLE)));
        builder.keyboardRow(List.of(button("🌍 " + BotButtons.TIMEZONE + ": " + zoneLabel,
                CallbackData.ZONE_MENU)));
        builder.keyboardRow(List.of(button("🔙 " + BotButtons.BACK_TO_MENU, CallbackData.MENU_MAIN)));
        return builder.build();
    }

    public InlineKeyboardMarkup getTimeZoneKeyboard(List<ZoneOption> options, String currentIana) {
        InlineKeyboardMarkup.InlineKeyboardMarkupBuilder builder = InlineKeyboardMarkup.builder();
        /*
         * Mini App сам определяет зону телефона и присылает её боту.
         * Кнопка требует HTTPS-адрес, поэтому без настроенного URL её нет,
         * а города ниже остаются рабочим запасным вариантом.
         *
         * Здесь именно callback, а не web_app: Telegram доставляет web_app_data
         * только для Mini App, открытого кнопкой reply-клавиатуры. Поэтому
         * сначала показываем такую кнопку (getMiniAppReplyKeyboard).
         */
        if (botProperties.hasMiniApp()) {
            builder.keyboardRow(List.of(button(MINI_APP_BUTTON_TEXT, CallbackData.ZONE_AUTO)));
        }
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

    /*
     * Кнопка запуска Mini App обязана быть KeyboardButton.web_app: только для
     * неё Telegram присылает боту web_app_data с определённой зоной.
     *
     * oneTimeKeyboard здесь не используем: после первого нажатия Telegram прячет
     * такую клавиатуру, и следующее сообщение с ней уже не показывает кнопку.
     * resizeKeyboard компактно укладывает единственную кнопку.
     *
     * null — Mini App не настроен; вызывающий код тогда показывает ошибку.
     */
    public ReplyKeyboardMarkup getMiniAppReplyKeyboard() {
        if (!botProperties.hasMiniApp()) {
            return null;
        }
        return ReplyKeyboardMarkup.builder()
                .keyboardRow(new KeyboardRow(List.of(KeyboardButton.builder()
                        .text(MINI_APP_BUTTON_TEXT)
                        .webApp(new WebAppInfo(botProperties.getMiniAppUrl()))
                        .build())))
                .resizeKeyboard(true)
                .build();
    }

    /*
     * Клавиатура после сохранения зоны из Mini App: Mini App закрывается,
     * поэтому нужен явный путь обратно в мастер или в главное меню.
     */
    public InlineKeyboardMarkup getZoneSavedKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(button("⚙️ " + BotButtons.SETUP, CallbackData.MENU_SETUP)))
                .keyboardRow(List.of(button("🏠 " + BotButtons.MAIN_MENU, CallbackData.MENU_MAIN)))
                .build();
    }

    private String notificationsLabel(boolean enabled) {
        return (enabled ? "🔔 " : "🔕 ") + BotButtons.NOTIFICATIONS + ": "
                + (enabled ? "включены" : "отключены");
    }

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

    public InlineKeyboardMarkup getBackToNewCardMenuKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(button("🔙 " + BotButtons.BACK, CallbackData.MENU_NEW_CARD)))
                .build();
    }

    public InlineKeyboardMarkup getMonthlyNotificationKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(button("⚙️ " + BotButtons.SETUP, CallbackData.MENU_SETUP)))
                .build();
    }

    public InlineKeyboardMarkup getBackToCardMenuKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(button("🔙 " + BotButtons.BACK, CallbackData.CARD_MENU)))
                .build();
    }

    public InlineKeyboardMarkup getCardSearchMenuKeyboard() {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(List.of(button("🏪 " + BotButtons.CARD_BY_STORE, CallbackData.CARD_BY_STORE)))
                .keyboardRow(List.of(button("🗂 " + BotButtons.CARD_BY_CATEGORY, CallbackData.CARD_BY_CATEGORY)))
                .keyboardRow(List.of(button("🔢 " + BotButtons.CARD_BY_MCC, CallbackData.CARD_BY_MCC)))
                .keyboardRow(List.of(button("🔙 " + BotButtons.BACK_TO_MENU, CallbackData.MENU_MAIN)))
                .build();
    }

    private boolean isAllPurchases(BankCategoryDto bankCategory) {
        return ALL_PURCHASES_SLUG.equals(bankCategory.slug())
                || ALL_PURCHASES_NAMES.contains(bankCategory.displayName());
    }

    private InlineKeyboardButton button(String text, String callbackData) {
        return InlineKeyboardButton.builder()
                .text(text)
                .callbackData(callbackData)
                .build();
    }

    private InlineKeyboardButton urlButton(String text, String url) {
        return InlineKeyboardButton.builder()
                .text(text)
                .url(url)
                .build();
    }

    private String buildShareUrl() {
        return String.format(
                SHARE_URL_TEMPLATE,
                botProperties.getBotUsername(),
                URLEncoder.encode(SHARE_INVITE_TEXT, StandardCharsets.UTF_8));
    }
}
