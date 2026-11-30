package com.djonique.cashbackadvbot.bot;

/*
 * Значения callback_data для inline-кнопок.
 *
 * Формат: <раздел>:<действие>[:<параметр>]. По префиксу
 * MenuHandler решает, какому хендлеру отдать нажатие, а параметр
 * (id банка, зоны, суммы) разбирает уже сам хендлер.
 *
 * Ограничение Telegram — 64 байта на callback_data. Поэтому здесь только
 * короткие латинские префиксы и числа, без названий и текста. Русские подписи
 * живут на кнопке, а не в callback-данных.
 */
public final class CallbackData {

    public static final String MENU_MAIN = "menu:main";
    public static final String MENU_CHOOSE = "menu:choose";
    public static final String MENU_SETUP = "menu:setup";
    public static final String MENU_MY_SELECTIONS = "menu:my_selections";
    public static final String MENU_NEW_CARD = "menu:new_card";
    public static final String MENU_SUPPORT = "menu:support";
    public static final String MENU_HELP = "menu:help";

    public static final String CARD_MENU = "card:menu";
    public static final String CARD_BY_CATEGORY = "card:by_category";
    public static final String CARD_BY_MCC = "card:by_mcc";
    public static final String CARD_BY_STORE = "card:by_store";

    public static final String SETUP_BANK_PREFIX = "setup:bank:";
    public static final String SETUP_TOGGLE_PREFIX = "setup:toggle:";
    public static final String SETUP_DONE = "setup:done";

    public static final String NOTIFY_TOGGLE = "notify:toggle";
    public static final String ZONE_MENU = "zone:menu";
    public static final String ZONE_SET_PREFIX = "zone:set:";

    public static final String NEW_CARD_PREFIX = "new_card:";

    public static final String DONATE_STARS = "donate:stars";
    public static final String DONATE_STAR_PREFIX = "donate:star:";
    public static final String SUPPORT_100 = "support:100";
    public static final String SUPPORT_299 = "support:299";
    public static final String SUPPORT_500 = "support:500";
    public static final String SUPPORT_CUSTOM = "support:custom";

    public static final String HELP_GENERAL = "help:general";
    public static final String HELP_SETUP = "help:setup";
    public static final String HELP_STORE = "help:store";
    public static final String HELP_CATEGORY = "help:category";
    public static final String HELP_MCC = "help:mcc";

    // Класс-констант: экземпляры не нужны.
    private CallbackData() {
    }
}
