package com.djonique.cashbackadvbot.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/*
 * Выставленный счёт на донат — строка таблицы payment_invoice.
 *
 * Нужен, чтобы проверять платёж в PreCheckoutQuery: Telegram присылает обратно
 * только payload, и по нему мы находим, на какую сумму и для какого чата
 * выставлялся счёт. Без этой таблицы любой мог бы подделать сумму.
 *
 * Статус проходит путь CREATED -> PAID. Счёт старше 24 часов считается
 * просроченным и отклоняется в validatePreCheckout.
 */
@Entity
@Table(name = "payment_invoice")
@Getter
@Setter
@NoArgsConstructor
public class PaymentInvoice {

    public static final String STATUS_CREATED = "CREATED";
    public static final String STATUS_PAID = "PAID";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /*
     * Уникальная метка счёта, которую мы сами генерируем и отдаём Telegram.
     * Уникальность не даёт двум заказам случайно получить один payload
     * и перепутать, кто и за что платит.
     */
    @Column(name = "payload", nullable = false, length = 64, unique = true)
    private String payload;

    @Column(name = "telegram_chat_id", nullable = false)
    private Long telegramChatId;

    @Column(name = "amount", nullable = false)
    private Long amount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "status", nullable = false, length = 20)
    private String status = STATUS_CREATED;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "paid_at")
    private Instant paidAt;
}
