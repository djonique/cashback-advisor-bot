package com.djonique.cashbackadvbot.dto;

import java.math.BigDecimal;
import java.util.*;

/*
 * Черновик настройки кешбэка — то, что лежит в user_state.context (JSONB),
 * пока пользователь проходит мастер.
 *
 * Четыре поля описывают весь прогресс:
 *
 * - bankId — какой банк настраивается;
 * - selectedCategoryIds — что пользователь выбрал (для итогового сохранения);
 * - percents — уже введённые проценты по категориям;
 * - pendingCategories — очередь категорий, для которых процент ещё не введён.
 *
 * Благодаря этому состояние переживает рестарт бота: после перезапуска достаточно
 * прочитать JSONB и продолжить с той же категории.
 *
 * Параметр bankId: выбранный банк
 * Параметр selectedCategoryIds: выбранные категории (порядок выбора сохраняется)
 * Параметр percents: введённые проценты: categoryId → процент
 * Параметр pendingCategories: категории, ожидающие ввода процента, в порядке показа
 */
public record SelectionContext(
        Long bankId,
        Set<Long> selectedCategoryIds,
        Map<Long, BigDecimal> percents,
        List<Long> pendingCategories) {

    /*
     * Компактный конструктор защищает инварианты записи.
     *
     * Зачем: контекст приходит из JSON, где списки/множества могут быть null,
     * и его же читают несколько потоков в рамках обработки чата. Приводим null
     * к пустым коллекциям и оборачиваем в неизменяемые — так никто случайно не
     * изменит сохранённый черновик, а код-потребитель не обязан проверять на null.
     */
    public SelectionContext {
        selectedCategoryIds = selectedCategoryIds == null
                ? Set.of()
                : Collections.unmodifiableSet(new LinkedHashSet<>(selectedCategoryIds));
        percents = percents == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(percents));
        pendingCategories = pendingCategories == null
                ? List.of()
                : List.copyOf(pendingCategories);
    }
}
