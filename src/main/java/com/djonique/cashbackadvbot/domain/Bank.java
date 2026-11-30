package com.djonique.cashbackadvbot.domain;

import com.djonique.cashbackadvbot.service.BankCatalogService;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/*
 * Банк из справочника — строка таблицы bank.
 *
 * Справочник полностью статичен: он грузится миграциями Flyway и меняется только
 * новой миграцией. Поэтому сервисы читают его один раз при старте и держат в памяти
 * (см. BankCatalogService). В этой сущности намеренно НЕТ процентов кешбэка:
 * проценты — пользовательские и живут в UserBankSelection.
 */
@Entity
@Table(name = "bank")
@Getter
@Setter
@NoArgsConstructor
public class Bank {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "slug", nullable = false, length = 50)
    private String slug;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder;
}
