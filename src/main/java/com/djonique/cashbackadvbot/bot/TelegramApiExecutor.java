package com.djonique.cashbackadvbot.bot;

import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.bots.AbsSender;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.exceptions.TelegramApiRequestException;

/*
 * Единая точка вызова Telegram API с ретраями.
 *
 * Зачем это отдельный бин, а не try/catch в каждом месте: правила повтора должны
 * быть одинаковыми для сообщений, редактирования, счётов и ответа на pre-checkout.
 * Кроме того, здесь собрана защита от двух реальных проблем Telegram — временных
 * 5xx/429 и гигантского Retry-After, из-за которого поток мог бы уснуть
 * на сутки и заблокировать полосу чата.
 */
@Component
public class TelegramApiExecutor {

    private static final int MAX_ATTEMPTS = 3;
    private static final long BASE_BACKOFF_MS = 300L;
    /*
     * Telegram может прислать огромный Retry-After (например, 86400 секунд).
     * Без верхней границы поток заснул бы на сутки и заблокировал чат-полосу.
     */
    private static final long MAX_RETRY_AFTER_MS = 5_000L;

    /*
     * Выполняет вызов Telegram и повторяет его при временных ошибках.
     *
     * Различаем два типа сбоя:
     *
     * - TelegramApiRequestException с кодом 429 или 5xx — повторяем,
     *       уважая retry_after из ответа;
     * - прочие TelegramApiException (сеть, таймаут) — повторяем
     *       с линейной паузой.
     *
     * После #MAX_ATTEMPTS попыток исключение уходит вызывающему: дальше
     * решать ему (например, рассылка не ставит отметку и попробует в следующий тик).
     *
     * Параметр sender: бот, через который выполняется вызов
     * Параметр call: само действие, например s -> s.execute(message)
     * Возвращает: результат вызова
     * Бросает TelegramApiException: если все попытки исчерпаны или ошибка не повторяемая
     */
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

    /*
     * Стоит ли повторять запрос после ошибки Telegram.
     *
     * Повторяем только 429 (лимит запросов) и 5xx (временная проблема на стороне
     * Telegram). Остальные 4xx — это наша ошибка (неверный chatId, нет прав,
     * пустой текст), и повтор её не исправит, только потратит попытки и время.
     */
    private boolean isRetryable(TelegramApiRequestException e) {
        Integer code = e.getErrorCode();
        return code != null && (code == 429 || code >= 500);
    }

    /*
     * Сколько ждать перед следующей попыткой.
     *
     * Если Telegram сам прислал retry_after — уважаем его, но обрезаем
     * сверху: иначе один ответ «подождите 24 часа» остановил бы обработку чата.
     * Если параметра нет — используем экспоненциальную паузу 300/600/1200 мс.
     */
    private long retryAfterMs(TelegramApiRequestException e, int attempt) {
        long requested;
        if (e.getParameters() != null && e.getParameters().getRetryAfter() != null) {
            requested = e.getParameters().getRetryAfter() * 1000L;
        } else {
            requested = BASE_BACKOFF_MS * (1L << (attempt - 1));
        }
        return Math.min(requested, MAX_RETRY_AFTER_MS);
    }

    /*
     * Пауза перед повтором с корректной реакцией на остановку приложения.
     *
     * После shutdownNow() флаг прерывания должен остаться выставленным,
     * а цикл ретраев — остановиться немедленно. Иначе каждый следующий
     * Thread.sleep бросал бы исключение мгновенно, превращая ретраи
     * в плотный busy-loop на уже останавливающемся потоке.
     */
    private void sleep(long millis) throws TelegramApiException {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TelegramApiException("Ожидание перед повтором прервано", e);
        }
    }

    /*
     * Действие, которое нужно выполнить с повторами.
     *
     * Функциональный интерфейс позволяет передавать лямбду прямо в
     * #executeWithRetry и не заводить по классу на каждый тип запроса
     * Telegram. AbsSender приходит параметром, потому что бот становится
     * доступен только после связывания с сессией.
     */
    @FunctionalInterface
    public interface ApiCall<T> {
        T run(AbsSender sender) throws TelegramApiException;
    }
}
