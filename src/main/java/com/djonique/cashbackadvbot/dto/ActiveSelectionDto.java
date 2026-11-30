package com.djonique.cashbackadvbot.dto;

import java.math.BigDecimal;

/*
 * Один активный выбор пользователя за текущий месяц в «плоском» виде.
 *
 * Зачем DTO, а не UserBankSelection: сервису рекомендаций не нужны ленивые
 * прокси JPA. Если бы он работал с сущностью, обращение к bank.getName()
 * вне транзакции упало бы с LazyInitializationException, а внутри — дало бы
 * N+1 запрос. Здесь читается один проекционный запрос, и дальше работа идёт с
 * обычными значениями.
 *
 * Параметр bankId: id банка — по нему выбираем лучший процент среди категорий банка
 * Параметр bankName: название для ответа пользователю
 * Параметр categoryId: id категории — по нему проверяем пары банк↔категория
 * Параметр categorySlug: технический slug; по нему узнаём категорию «Все покупки»
 * Параметр categoryName: название категории для ответа
 * Параметр percent: введённый пользователем процент (может быть null, тогда сортируется последним)
 */
public record ActiveSelectionDto(
        Long bankId,
        String bankName,
        Long categoryId,
        String categorySlug,
        String categoryName,
        BigDecimal percent) {
}
