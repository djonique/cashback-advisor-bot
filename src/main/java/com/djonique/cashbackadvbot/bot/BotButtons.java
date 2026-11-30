package com.djonique.cashbackadvbot.bot;

/*
 * Подписи кнопок нижней клавиатуры (ReplyKeyboard).
 *
 * Важно понимать: у таких кнопок нет callback-данных — Telegram присылает в чат
 * обычный текст подписи. Поэтому CashbackTelegramBot и хендлеры сравнивают
 * текст сообщения именно с этими константами. Если поменять строку здесь, её нужно
 * поменять и в месте сравнения, иначе кнопка «перестанет работать».
 *
 * Держим подписи в одном классе, чтобы не искать по проекту одинаковые литералы.
 */
public final class BotButtons {

    public static final String MAIN_MENU = "Главное меню";
    public static final String CHOOSE_CARD = "Подобрать карту";
    public static final String SETUP = "Настроить кешбэк";
    public static final String NEW_CARD = "Оформить новую карту";
    public static final String SUPPORT = "Поддержать проект";
    public static final String HELP = "Помощь";

    public static final String CARD_BY_STORE = "По названию магазина";
    public static final String CARD_BY_CATEGORY = "По категории кешбэка";
    public static final String CARD_BY_MCC = "По MCC-коду";

    public static final String BACK_TO_MENU = "Назад в меню";
    public static final String BACK = "Назад";
    public static final String DONE = "Готово";

    public static final String NOTIFICATIONS = "Напоминания";
    public static final String TIMEZONE = "Часовой пояс";

    public static final String DONATE_STARS = "Звездами Telegram";
    public static final String DONATE_CUSTOM = "Своя сумма";

    public static final String HELP_GENERAL = "Как пользоваться ботом";
    public static final String HELP_SETUP = "Как настроить кешбэк";
    public static final String HELP_STORE = "Поиск по магазину";
    public static final String HELP_CATEGORY = "Поиск по категории";
    public static final String HELP_MCC = "Поиск по МСС-коду";

    // Класс-констант: экземпляры не нужны.
    private BotButtons() {
    }
}
