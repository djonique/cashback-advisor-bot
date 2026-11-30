package com.djonique.cashbackadvbot.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/*
 * Выбор пользователя: «по этой карте за эту категорию в этом месяце — такой процент».
 *
 * Ключевое бизнес-правило проекта: процент хранится ЗДЕСЬ, а не в справочнике банков.
 * Банк лишь говорит, какие категории у него есть (bank_category); сколько
 * процентов пользователь получает — его собственное решение, поэтому одна и та же
 * карта у двух людей может иметь разные значения.
 *
 * Записи не удаляются при смене месяца: сброс «ленивый», чтение всегда фильтрует по
 * текущему year_month пользователя, а фоновая задача чистит совсем старые строки.
 */
@Entity
@Table(name = "user_bank_selection")
@Getter
@Setter
@NoArgsConstructor
public class UserBankSelection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bank_id", nullable = false)
    private Bank bank;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    /*
     * Месяц в формате YYYY-MM в зоне пользователя (не системной!).
     * Строка, а не date, потому что сравнивать и фильтровать «месяц целиком» так проще,
     * и формат совпадает с app_user.last_notified_month.
     */
    @Column(name = "year_month", nullable = false, length = 7)
    private String yearMonth;

    /*
     * Процент кешбэка, который ввёл пользователь (0 < p <= 100, масштаб 2).
     * precision = 5 хватает на 100.00: три знака до запятой и два после.
     */
    @Column(name = "cashback_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal cashbackPercent;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
