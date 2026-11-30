package com.djonique.cashbackadvbot.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/*
 * Синоним названия категории — таблица category_alias.
 *
 * Нужен, чтобы «кафе», «рестораны» и «общепит» находили одну и ту же категорию.
 * Алиасы загружаются в память вместе с категориями, поэтому поиск по тексту
 * не делает запросов в БД.
 */
@Entity
@Table(name = "category_alias")
@Getter
@Setter
@NoArgsConstructor
public class CategoryAlias {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(name = "alias", nullable = false, length = 100)
    private String alias;
}
