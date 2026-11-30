package com.djonique.cashbackadvbot.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/*
 * Общая категория кешбэка (супермаркеты, АЗС, фастфуд и т.п.) — таблица category.
 *
 * Категории не привязаны к банку напрямую: связь «банк умеет эту категорию» живёт
 * в BankCategory. Поэтому один и тот же «Фастфуд» существует в единственном
 * экземпляре, а банки ссылаются на него.
 */
@Entity
@Table(name = "category")
@Getter
@Setter
@NoArgsConstructor
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "slug", nullable = false, length = 50)
    private String slug;

    @OneToMany(mappedBy = "category")
    private List<CategoryAlias> aliases;
}
