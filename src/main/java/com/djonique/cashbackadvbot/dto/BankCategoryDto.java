package com.djonique.cashbackadvbot.dto;

/*
 * Категория в разрезе конкретного банка — то, что показывается на кнопках мастера.
 *
 * id — это id связи bank_category, а не категории: именно по нему
 * мастер понимает, какую категорию банка выбрал пользователь.
 *
 * Параметр id: id связи банк↔категория (для callback-данных кнопки)
 * Параметр slug: технический идентификатор категории
 * Параметр displayName: название с учётом локального имени банка
 */
public record BankCategoryDto(Long id, String slug, String displayName) {
}
