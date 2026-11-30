package com.djonique.cashbackadvbot.repository;

import com.djonique.cashbackadvbot.domain.PaymentInvoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

/*
 * Выставленные счета на донат.
 *
 * Счёт нужен как якорь проверки: Telegram возвращает только payload,
 * и по нему мы восстанавливаем ожидаемую сумму, валюту, чат и статус.
 */
@Repository
public interface PaymentInvoiceRepository extends JpaRepository<PaymentInvoice, Long> {

    /*
     * Находит счёт по payload из PreCheckoutQuery.
     *
     * Spring Data генерирует WHERE payload = ?. Колонка уникальна,
     * поэтому результат — Optional: либо ровно один счёт, либо его нет
     * (например, payload подделан).
     */
    Optional<PaymentInvoice> findByPayload(String payload);

    /*
     * Переводит счёт в статус «оплачен».
     *
     * Условие status = CREATED в UPDATE — это защита от повторной оплаты:
     * второй successful_payment по тому же payload уже не изменит строку
     * и вернёт 0. Проверка и запись выполняются одним атомарным UPDATE,
     * поэтому гонка двух доставок не может провести оплату дважды.
     *
     * Возвращает: 1, если статус действительно сменился; 0 — если счёт
     * уже был оплачен или не найден
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE PaymentInvoice i
            SET i.status = :paidStatus, i.paidAt = :paidAt
            WHERE i.payload = :payload
              AND i.status = :createdStatus
            """)
    int markPaid(@Param("payload") String payload,
                 @Param("paidStatus") String paidStatus,
                 @Param("createdStatus") String createdStatus,
                 @Param("paidAt") Instant paidAt);
}
