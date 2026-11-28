package com.djonique.cashbackadvbot.bot;

import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.bots.AbsSender;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.exceptions.TelegramApiRequestException;

@Component
public class TelegramApiExecutor {

    private static final int MAX_ATTEMPTS = 3;
    private static final long BASE_BACKOFF_MS = 300L;
    /*
     * Telegram может прислать огромный Retry-After (например, 86400 секунд).
     * Без верхней границы поток заснул бы на сутки и заблокировал чат-полосу.
     */
    private static final long MAX_RETRY_AFTER_MS = 5_000L;

    public <T> T executeWithRetry(AbsSender sender, ApiCall<T> call) throws TelegramApiException {
        for (int attempt = 1; ; attempt++) {
            try {
                return call.run(sender);
            } catch (TelegramApiRequestException e) {
                if (attempt >= MAX_ATTEMPTS || !isRetryable(e)) {
                    throw e;
                }
                sleep(retryAfterMs(e, attempt));
            } catch (TelegramApiException e) {
                if (attempt >= MAX_ATTEMPTS) {
                    throw e;
                }
                sleep(Math.min(BASE_BACKOFF_MS * attempt, MAX_RETRY_AFTER_MS));
            }
        }
    }

    private boolean isRetryable(TelegramApiRequestException e) {
        Integer code = e.getErrorCode();
        return code != null && (code == 429 || code >= 500);
    }

    private long retryAfterMs(TelegramApiRequestException e, int attempt) {
        long requested;
        if (e.getParameters() != null && e.getParameters().getRetryAfter() != null) {
            requested = e.getParameters().getRetryAfter() * 1000L;
        } else {
            requested = BASE_BACKOFF_MS * (1L << (attempt - 1));
        }
        return Math.min(requested, MAX_RETRY_AFTER_MS);
    }

    private void sleep(long millis) throws TelegramApiException {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            /*
             * После shutdownNow()/cancel флаг прерывания должен остаться
             * выставленным, а цикл ретраев — остановиться немедленно.
             * Иначе каждый следующий Thread.sleep бросал бы исключение
             * мгновенно, превращая ретраи в плотный busy-loop.
             */
            Thread.currentThread().interrupt();
            throw new TelegramApiException("Ожидание перед повтором прервано", e);
        }
    }

    @FunctionalInterface
    public interface ApiCall<T> {
        T run(AbsSender sender) throws TelegramApiException;
    }
}
