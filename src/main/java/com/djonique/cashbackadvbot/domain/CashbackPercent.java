package com.djonique.cashbackadvbot.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.regex.Pattern;

/*
 * Разбор и валидация процента кешбэка, который вводит пользователь.
 *
 * Проценты в проекте не хранятся в справочнике банков: их вводит сам пользователь,
 * поэтому весь ввод проходит через этот класс. Формат ограничен регуляркой и длиной,
 * чтобы в BigDecimal не попали огромные экспоненты вроде 1E+999999
 * (такой new BigDecimal съел бы память и время).
 */
public final class CashbackPercent {

    // Верхняя граница: кешбэк больше 100% невозможен и почти всегда означает опечатку.
    public static final BigDecimal MAX = BigDecimal.valueOf(100);

    /*
     * Разрешено: 1–3 цифры целой части и необязательные 1–2 знака после точки/запятой.
     * Максимальная длина 6 символов отсекает мусор ещё до компиляции BigDecimal.
     */
    private static final Pattern INPUT_PATTERN = Pattern.compile("\\d{1,3}([.,]\\d{1,2})?");
    private static final int MAX_INPUT_LENGTH = 6;

    // Утилитный класс: экземпляры не нужны, все методы статические.
    private CashbackPercent() {
    }

    /*
     * Превращает текст из чата в процент кешбэка.
     *
     * Зачем: пользователь может написать «5», «5,5» или «7.25». Запятую приводим к точке,
     * потому что на русской раскладке её нажимают чаще. Возвращаем Optional, а не
     * бросаем исключение: неверный ввод — это обычный сценарий диалога, а не авария.
     *
     * Параметр input: сырой текст из сообщения Telegram
     * Возвращает: процент с точностью до двух знаков либо Optional#empty() при любом
     * несоответствии формату или диапазону
     */
    public static Optional<BigDecimal> parse(String input) {
        if (input == null) {
            return Optional.empty();
        }
        String normalized = input.trim().replace(',', '.');
        if (normalized.isEmpty()
                || normalized.length() > MAX_INPUT_LENGTH
                || !INPUT_PATTERN.matcher(normalized).matches()) {
            return Optional.empty();
        }

        /*
         * Округляем до копеек процента (например, 5.555 -> 5.56), чтобы значение
         * совпадало с точностью колонки cashback_percent (scale = 2) и не падало
         * при сохранении.
         */
        BigDecimal percent = new BigDecimal(normalized).setScale(2, RoundingMode.HALF_UP);
        return isValid(percent) ? Optional.of(percent) : Optional.empty();
    }

    /*
     * Проверяет бизнес-правило «0 < процент <= 100».
     *
     * Отдельный метод нужен, чтобы одну и ту же границу проверяли и разбор текста,
     * и сервисы при сохранении: иначе правила разъедутся и в БД попадёт 0 или 150.
     *
     * Параметр percent: значение для проверки; null считается невалидным
     */
    public static boolean isValid(BigDecimal percent) {
        return percent != null
                && percent.signum() > 0
                && percent.compareTo(MAX) <= 0;
    }
}
