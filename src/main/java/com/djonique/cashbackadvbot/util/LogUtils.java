package com.djonique.cashbackadvbot.util;

import java.util.regex.Pattern;

/*
 * Утилиты для безопасного логирования: маскирование chat_id и токенов Telegram.
 *
 * Логи — самый вероятный канал утечки секретов: токен может попасть в текст
 * исключения как часть URL. Поэтому перед записью в лог сообщение прогоняется
 * через #sanitize, а идентификатор чата — через #maskChatId.
 */
public final class LogUtils {

    private static final Pattern BOT_TOKEN = Pattern.compile("bot\\d+:[A-Za-z0-9_-]+");
    private static final Pattern PAYMENT_PROVIDER_TOKEN =
            Pattern.compile("\\b\\d{6,12}:(?:TEST|LIVE):[A-Za-z0-9_-]+\\b");
    // Токен вида 123456789:ABCdef... — в том числе без префикса bot (например, в URL).
    private static final Pattern TELEGRAM_TOKEN =
            Pattern.compile("\\b\\d{6,12}:[A-Za-z0-9_-]{20,}\\b");

    private LogUtils() {
    }

    /*
     * Маскирует chat_id, оставляя последние 4 цифры.
     *
     * Полный id позволяет связать сообщения с конкретным человеком, поэтому в
     * логах его быть не должно. Четырёх цифр достаточно, чтобы различать
     * пользователей при разборе инцидента.
     */
    public static String maskChatId(Long chatId) {
        if (chatId == null) {
            return "null";
        }
        String value = chatId.toString();
        return value.length() <= 4 ? "***" : "***" + value.substring(value.length() - 4);
    }

    /*
     * Собирает сообщения всей цепочки cause: токен может быть не в верхнем
     * исключении, а в обёрнутом (например, в URL из IOException).
     *
     * Порядок замен важен: сначала узкие шаблоны (bot<цифры>:..., платёжный
     * провайдер), потом общий токен — иначе общий шаблон съел бы часть строки
     * и специальные метки перестали бы быть различимыми.
     */
    public static String sanitize(Throwable throwable) {
        if (throwable == null) {
            return "null";
        }
        StringBuilder chain = new StringBuilder();
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            String message = current.getMessage();
            chain.append(message == null ? current.getClass().getSimpleName() : message);
            if (current.getCause() != null) {
                chain.append(" <- ");
            }
            if (current.getCause() == current) {
                break; // защита от циклической цепочки cause
            }
        }
        String sanitized = BOT_TOKEN.matcher(chain).replaceAll("bot<TOKEN>");
        sanitized = PAYMENT_PROVIDER_TOKEN.matcher(sanitized).replaceAll("<PAYMENT_PROVIDER_TOKEN>");
        return TELEGRAM_TOKEN.matcher(sanitized).replaceAll("<TOKEN>");
    }
}
