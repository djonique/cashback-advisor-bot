package com.djonique.cashbackadvbot.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/*
 * Магазин из каталога — строка таблицы store.
 *
 * Нужен, чтобы по названию («Пятёрочка») понять MCC и категорию покупки. Каталог
 * тоже статичен: StoreCatalogService загружает его целиком при старте и
 * ищет в памяти, поэтому поход в БД на каждое сообщение не нужен.
 */
@Entity
@Table(name = "store")
@Getter
@Setter
@NoArgsConstructor
public class Store {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "aliases", length = 500)
    private String aliases;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(name = "mcc_code", nullable = false, length = 4)
    private String mccCode;
}
