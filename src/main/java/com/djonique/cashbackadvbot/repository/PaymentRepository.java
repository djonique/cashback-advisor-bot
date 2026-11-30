package com.djonique.cashbackadvbot.repository;

import com.djonique.cashbackadvbot.domain.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/*
 * Подтверждённые донаты.
 *
 * Особенность: вставка написана нативным SQL с ON CONFLICT DO NOTHING,
 * потому что это единственный надёжный способ сделать обработку платежа
 * идемпотентной. «Проверить, потом вставить» не годится: между SELECT и INSERT
 * успевает прийти повторная доставка, и один из запросов упадёт.
 */
@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    /*
     * Записывает донат, если платежа с таким telegram_payment_charge_id ещё нет.
     *
     * Возвращает число вставленных строк: 1 — платёж новый, 0 — уже был
     * обработан. По этому признаку вызывающий код решает, благодарить ли пользователя
     * повторно, и именно это защищает от двойного начисления.
     *
     * now() для created_at берётся из БД, чтобы время не зависело
     * от часов приложения и оставалось согласованным между инстансами.
     */
    @Modifying
    @Query(value = """
            INSERT INTO payment (
                user_id,
                telegram_payment_charge_id,
                provider_payment_charge_id,
                invoice_payload,
                amount,
                currency,
                created_at
            ) VALUES (
                :userId,
                :telegramChargeId,
                :providerChargeId,
                :invoicePayload,
                :amount,
                :currency,
                now()
            )
            ON CONFLICT (telegram_payment_charge_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("userId") Long userId,
                       @Param("telegramChargeId") String telegramChargeId,
                       @Param("providerChargeId") String providerChargeId,
                       @Param("invoicePayload") String invoicePayload,
                       @Param("amount") long amount,
                       @Param("currency") String currency);
}
