package com.djonique.cashbackadvbot.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/*
 * Тесты TextLimiter: обрезка текста под лимит Telegram.
 *
 * Здесь важны граничные случаи: null, текст ровно по лимиту, крошечный
 * лимит и суррогатная пара. Последнее — самая частая причина «битых» эмодзи.
 */
class TextLimiterTest {

    /*
     * null остаётся null (вызывающий сам решает, что отправить),
     * а короткий текст не меняется.
     */
    @Test
    void shouldReturnNull_andShortTextUnchanged() {
        assertThat(TextLimiter.truncate(null)).isNull();
        assertThat(TextLimiter.truncate("короткий текст")).isEqualTo("короткий текст");
    }

    // Ровно лимит — обрезать нечего, многоточие добавлять не нужно.
    @Test
    void shouldNotChangeTextOfExactMaxLength() {
        String text = "a".repeat(TextLimiter.TELEGRAM_MAX_LENGTH);

        assertThat(TextLimiter.truncate(text)).isEqualTo(text);
    }

    /*
     * Длинный текст обрезается ровно до лимита и получает многоточие.
     * Длина результата не должна превышать лимит ни на символ.
     */
    @Test
    void shouldCutTextToLimitAndAddEllipsis() {
        String text = "a".repeat(TextLimiter.TELEGRAM_MAX_LENGTH + 500);

        String result = TextLimiter.truncate(text);

        assertThat(result).hasSize(TextLimiter.TELEGRAM_MAX_LENGTH);
        assertThat(result).endsWith("…");
    }

    /*
     * Эмодзи после обрезки должен остаться целым: половина суррогатной пары
     * в сообщении выглядит как «кракозябра» и может сломать отправку.
     */
    @Test
    void shouldNotSplitSurrogatePair_whenCutFallsInsideEmoji() {
        /*
         * Эмодзи занимает две UTF-16 единицы: обрезка не должна оставить половину.
         * 3998 'a' + эмодзи: граница обрезки попадает ровно между его половинами.
         */
        String text = "a".repeat(3998) + "😀" + "b".repeat(100);

        String result = TextLimiter.truncate(text, 4000);

        assertThat(result.length()).isLessThanOrEqualTo(4000);
        assertThat(result).endsWith("…");
        assertThat(Character.isHighSurrogate(result.charAt(result.length() - 2))).isFalse();
    }

    /*
     * Крошечные лимиты не должны приводить к отрицательной длине подстроки.
     * 0 — пустая строка, 1 — только многоточие.
     */
    @Test
    void shouldHandleEdgeMaxLengths() {
        assertThat(TextLimiter.truncate("abcdef", 0)).isEmpty();
        assertThat(TextLimiter.truncate("abcdef", 1)).isEqualTo("…");
        assertThat(TextLimiter.truncate("abcdef", 2)).isEqualTo("a…");
    }
}
