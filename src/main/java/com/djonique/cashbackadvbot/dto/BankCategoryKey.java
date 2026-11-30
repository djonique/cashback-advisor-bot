package com.djonique.cashbackadvbot.dto;

/*
 * Пара «банк + категория» как составной ключ множества.
 *
 * Зачем record: в рекомендации нужно быстро отвечать «эта пара допустима для этого
 * MCC?». record даёт готовые equals/hashCode, поэтому пара работает
 * как ключ в HashSet без ручного кода.
 *
 * Параметр bankId: id банка
 * Параметр categoryId: id категории
 */
public record BankCategoryKey(Long bankId, Long categoryId) {
}
