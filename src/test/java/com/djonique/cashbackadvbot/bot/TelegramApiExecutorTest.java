package com.djonique.cashbackadvbot.bot;

import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.meta.bots.AbsSender;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.exceptions.TelegramApiRequestException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/*
 * Тесты TelegramApiExecutor: успешный вызов и остановка по прерыванию.
 *
 * Основная ценность здесь — поведение при остановке приложения. Ретраи не должны
 * превращаться в busy-loop на уже прерываемом потоке, иначе JVM не завершится.
 */
class TelegramApiExecutorTest {

    private final TelegramApiExecutor executor = new TelegramApiExecutor();

    // Без ошибок исполнитель просто возвращает результат действия.
    @Test
    void shouldReturnResult_whenCallSucceeds() throws TelegramApiException {
        AbsSender sender = mock(AbsSender.class);

        String result = executor.executeWithRetry(sender, s -> "ok");

        assertThat(result).isEqualTo("ok");
    }

    /*
     * Регрессия: после shutdownNow() флаг прерывания должен остаться
     * выставленным, а цикл ретраев — остановиться сразу, иначе каждый
     * Thread.sleep падает мгновенно и получается busy-loop.
     *
     * Тест выставляет прерывание вручную и проверяет, что оно не «съедено»
     * обработкой исключения.
     */
    @Test
    void shouldStopRetryingAndKeepInterruptFlag_whenInterrupted() {
        AbsSender sender = mock(AbsSender.class);
        TelegramApiRequestException retryable = mock(TelegramApiRequestException.class);
        when(retryable.getErrorCode()).thenReturn(429);

        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(() -> executor.executeWithRetry(sender, s -> {
                throw retryable;
            }))
                    .isInstanceOf(TelegramApiException.class)
                    .hasMessageContaining("прервано");
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            // Иначе флаг протечёт в следующие тесты этого потока.
            Thread.interrupted();
        }
    }
}
