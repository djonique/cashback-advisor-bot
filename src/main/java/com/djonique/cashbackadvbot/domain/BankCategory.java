package com.djonique.cashbackadvbot.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/*
 * Связь «банк умеет такую-то категорию» — таблица bank_category.
 *
 * Именно здесь появляется локальное название банка: у Т-Банка «Супермаркеты» могут
 * называться иначе, чем у Сбера (local_name). Процентов тут нет специально:
 * банк заявляет только набор категорий, а процент вводит пользователь.
 */
@Entity
@Table(name = "bank_category")
@Getter
@Setter
@NoArgsConstructor
public class BankCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bank_id", nullable = false)
    private Bank bank;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(name = "local_name", length = 100)
    private String localName;

    /*
     * Название категории для показа пользователю.
     *
     * Зачем: в интерфейсе лучше писать «Супермаркеты» так, как их называет сам банк.
     * Если локального названия нет (или оно пустое), откатываемся к общему названию
     * категории — пользователь всё равно должен увидеть понятный текст, а не пустоту.
     *
     * Возвращает: локальное название банка либо общее название категории
     */
    public String getDisplayName() {
        return localName == null || localName.isBlank()
                ? category.getName()
                : localName;
    }
}
