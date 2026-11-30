package com.djonique.cashbackadvbot.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/*
 * Пользователь бота — одна строка таблицы app_user.
 *
 * Это корень почти всех связей: выборы категорий, состояние диалога и платежи
 * ссылаются на него по user_id. Идентифицируем пользователя по
 * telegram_chat_id, а не по username: username можно сменить в любой момент,
 * а chatId остаётся стабильным ключом переписки.
 *
 * Lombok: только @Getter/@Setter/@NoArgsConstructor. @Data запрещён —
 * он генерирует equals/hashCode по всем полям, а для JPA-сущности в связях
 * это ломает работу прокси Hibernate и приводит к лишним SELECT'ам.
 */
@Entity
@Table(name = "app_user")
@Getter
@Setter
@NoArgsConstructor
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Чат в Telegram: стабильный идентификатор пользователя во всех операциях бота.
    @Column(name = "telegram_chat_id", nullable = false)
    private Long telegramChatId;

    @Column(name = "username")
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
