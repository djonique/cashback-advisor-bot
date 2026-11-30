package com.djonique.cashbackadvbot.repository;

import com.djonique.cashbackadvbot.domain.PaymentInbox;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/*
 * Очередь сырых событий об оплате (inbox).
 *
 * Главная задача — не потерять факт оплаты. Поэтому здесь две атомарные операции:
 * идемпотентная вставка по chargeId и отметка processed_at только у ещё
 * не обработанной строки.
 */
@Repository
public interface PaymentInboxRepository extends JpaRepository<PaymentInbox, Long> {

    /*
     * Фиксирует платёж ровно один раз. При повторной доставке update
     * вернёт 0, а обработка продолжится по уже сохранённой записи.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            INSERT INTO payment_inbox (
                telegram_charge_id,
                telegram_chat_id,
                username,
                invoice_payload,
                provider_charge_id,
                amount,
                currency
            ) VALUES (
                :chargeId,
                :chatId,
                :username,
                :invoicePayload,
                :providerChargeId,
                :amount,
                :currency
            )
            ON CONFLICT (telegram_charge_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("chargeId") String chargeId,
                       @Param("chatId") Long chatId,
                       @Param("username") String username,
                       @Param("invoicePayload") String invoicePayload,
                       @Param("providerChargeId") String providerChargeId,
                       @Param("amount") long amount,
                       @Param("currency") String currency);

    /*
     * Ищет запись inbox по идентификатору списания Telegram.
     *
     * Нужен, когда вставка вернула 0: платёж уже приходил, и обрабатывать
     * его нужно по существующей строке, а не создавать новую.
     */
    Optional<PaymentInbox> findByTelegramChargeId(String telegramChargeId);

    /*
     * Пачка необработанных платежей в порядке поступления.
     * Отдельного захвата строк нет: приложение одно, а @Scheduled
     * с fixedDelay не запускает два прохода одновременно.
     */
    List<PaymentInbox> findTop200ByProcessedAtIsNullOrderByReceivedAtAsc();

    /*
     * Ставит отметку «обработано», но только если её ещё нет.
     *
     * Условие processed_at IS NULL делает операцию идемпотентной:
     * повторный проход фоновой задачи не перезапишет исходное время обработки.
     * Возвращаемое значение 0 означает «уже обработано» — это нормальная
     * ситуация, а не ошибка.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE payment_inbox
            SET processed_at = now()
            WHERE id = :id
              AND processed_at IS NULL
            """, nativeQuery = true)
    int markProcessed(@Param("id") Long id);
}
