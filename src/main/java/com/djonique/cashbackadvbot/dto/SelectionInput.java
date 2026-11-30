package com.djonique.cashbackadvbot.dto;

import java.math.BigDecimal;

/*
 * Одна пара «категория + процент» для сохранения выборов.
 *
 * Мастер собирает список таких пар и отдаёт его в SelectionService
 * одной транзакцией: либо сохранились все категории, либо ни одна.
 *
 * Параметр categoryId: id категории
 * Параметр percent: процент кешбэка (валидируется в сервисе)
 */
public record SelectionInput(Long categoryId, BigDecimal percent) {
}
