package com.djonique.cashbackadvbot.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "app_user")
@Getter
@Setter
@NoArgsConstructor
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "telegram_chat_id", nullable = false)
    private Long telegramChatId;

    @Column(name = "username", length = 255)
    private String username;

    /*
     * IANA-зона пользователя. В ней считается текущий месяц настроек
     * и время ежемесячного напоминания.
     */
    @Column(name = "timezone", nullable = false, length = 50)
    private String timezone = "Europe/Moscow";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    /*
     * Месяц (YYYY-MM), за который пользователь уже получил уведомление.
     * NULL — уведомление ещё не отправляли.
     */
    @Column(name = "last_notified_month", length = 7)
    private String lastNotifiedMonth;

    /*
     * Выбор пользователя: FALSE — ежемесячные напоминания отключены.
     * Платёжные сообщения от этого флага не зависят.
     */
    @Column(name = "notifications_enabled", nullable = false)
    private boolean notificationsEnabled = true;

    /*
     * Момент, когда Telegram ответил 403 (бот заблокирован).
     * Сбрасывается в upsert при следующем обращении пользователя.
     */
    @Column(name = "telegram_blocked_at")
    private Instant telegramBlockedAt;
}
