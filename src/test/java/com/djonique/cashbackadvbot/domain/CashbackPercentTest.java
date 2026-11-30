package com.djonique.cashbackadvbot.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/*
 * Тесты CashbackPercent: разбор и проверка процента кешбэка.
 *
 * Процент вводит человек, поэтому парсер должен быть терпимым к формату
 * (запятая, пробелы) и строгим к смыслу (диапазон 0–100). Эти тесты фиксируют
 * границы: что считается допустимым вводом, а что — ошибкой.
 */
class CashbackPercentTest {

    /*
     * Допустимые варианты: целое, дробное с запятой, граница 100 и лишние
     * пробелы по краям. Всё это должно превращаться в BigDecimal.
     */
    @Test
    void shouldParsePercent_whenInputIsValid() {
        assertThat(CashbackPercent.parse("5"))
                .hasValueSatisfying(percent -> assertThat(percent).isEqualByComparingTo("5"));
        assertThat(CashbackPercent.parse("5,5"))
                .hasValueSatisfying(percent -> assertThat(percent).isEqualByComparingTo("5.5"));
        assertThat(CashbackPercent.parse("100"))
                .hasValueSatisfying(percent -> assertThat(percent).isEqualByComparingTo("100"));
        assertThat(CashbackPercent.parse(" 7.25 "))
                .hasValueSatisfying(percent -> assertThat(percent).isEqualByComparingTo("7.25"));
    }

    /*
     * Ноль и отрицательные значения бессмысленны, больше 100 — невозможно.
     * Возвращается пустой java.util.Optional, а не исключение.
     */
    @Test
    void shouldRejectPercent_whenInputIsOutOfRange() {
        assertThat(CashbackPercent.parse("0")).isEmpty();
        assertThat(CashbackPercent.parse("-1")).isEmpty();
        assertThat(CashbackPercent.parse("100.01")).isEmpty();
        assertThat(CashbackPercent.parse("101")).isEmpty();
    }

    /*
     * Мусор и «почти числа» не должны проходить: пустая строка, буквы,
     * слишком много знаков после запятой, экспоненциальная запись.
     */
    @Test
    void shouldRejectPercent_whenInputHasUnexpectedFormat() {
        assertThat(CashbackPercent.parse("")).isEmpty();
        assertThat(CashbackPercent.parse("   ")).isEmpty();
        assertThat(CashbackPercent.parse("abc")).isEmpty();
        assertThat(CashbackPercent.parse("5,555")).isEmpty();
        assertThat(CashbackPercent.parse("1234")).isEmpty();
        assertThat(CashbackPercent.parse("1e5")).isEmpty();
    }

    /*
     * Огромные экспоненты — классический способ уронить парсер или получить
     * ArithmeticException. Должен вернуться пустой результат.
     */
    @Test
    void shouldRejectPercent_whenInputUsesHugeExponent() {
        assertThat(CashbackPercent.parse("1e999999999")).isEmpty();
        assertThat(CashbackPercent.parse("1e-999999999")).isEmpty();
    }

    /*
     * Проверка уже готового значения: используется при валидации входных
     * данных сервиса, где процент приходит не строкой.
     */
    @Test
    void shouldValidatePercentValue() {
        assertThat(CashbackPercent.isValid(new BigDecimal("5"))).isTrue();
        assertThat(CashbackPercent.isValid(new BigDecimal("100"))).isTrue();
        assertThat(CashbackPercent.isValid(new BigDecimal("0"))).isFalse();
        assertThat(CashbackPercent.isValid(new BigDecimal("100.01"))).isFalse();
        assertThat(CashbackPercent.isValid(null)).isFalse();
    }
}
