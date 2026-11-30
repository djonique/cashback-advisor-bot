package com.djonique.cashbackadvbot.dto;

import java.math.BigDecimal;

/*
 * Готовая рекомендация для ответа в чат: «банк — категория — процент».
 *
 * Ничего лишнего: сервис уже выбрал лучшую категорию для банка, поэтому хендлеру
 * остаётся только отформатировать текст.
 *
 * Параметр bankName: название банка
 * Параметр categoryName: категория, по которой сработал кешбэк
 * Параметр percent: процент, введённый пользователем
 */
public record RecommendationDto(String bankName, String categoryName, BigDecimal percent) {
}
