package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.domain.Category;
import com.djonique.cashbackadvbot.domain.MccCode;
import com.djonique.cashbackadvbot.domain.Store;
import com.djonique.cashbackadvbot.dto.ActiveSelectionDto;
import com.djonique.cashbackadvbot.dto.BankCategoryKey;
import com.djonique.cashbackadvbot.dto.RecommendationDto;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/*
 * Ядро рекомендации: по вводу пользователя выбирает, какая карта выгоднее.
 *
 * Алгоритм целиком опирается на память: выборы пользователя читаются одним
 * запросом, а справочники (магазины, MCC, категории) уже лежат в кэшах.
 * Поэтому ответ не зависит от количества запросов к БД на каждое сообщение.
 *
 * Логика в трёх шагах:
 *
 * - понять, что искать — MCC, магазин или категорию (#resolveTarget);
 * - отфильтровать выборы пользователя, подходящие под цель (#matches);
 * - оставить по одному лучшему предложению на банк и отсортировать по проценту.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CashbackAdvisorService {

    private static final String ALL_PURCHASES_SLUG = "all_purchases";

    /*
     * Имя счётчика поисков. Один счётчик с тегом type, а не три отдельных:
     * так в PromQL можно и суммировать всё вместе, и разбивать по типу
     * одним запросом, не зная заранее список типов.
     */
    private static final String SEARCH_COUNTER = "cashback_search_total";

    private final SelectionService selectionService;
    private final StoreCatalogService storeCatalogService;
    private final StaticCatalogService staticCatalogService;
    private final MeterRegistry meterRegistry;

    /*
     * Подбирает карты для запроса пользователя.
     *
     * Возвращает пустой список в двух честных случаях: пустой ввод и отсутствие
     * выборов за текущий месяц. Это не ошибка, а сигнал хендлеру показать
     * «сначала настройте категории» или «ничего не найдено».
     *
     * Один банк может подойти по нескольким категориям, но пользователю нужен
     * один лучший вариант на банк — иначе список дублировался бы и путал.
     *
     * Параметр userId: кому подбираем (его выборы и зона)
     * Параметр input: MCC из четырёх цифр, название магазина или категории
     * Возвращает: рекомендации по убыванию процента; пустой список, если подходящих нет
     */
    public List<RecommendationDto> recommend(Long userId, String input) {
        if (input == null || input.isBlank()) {
            return List.of();
        }

        /*
         * Тип запроса определяем до чтения выборов: метрика должна учитывать
         * все поиски, в том числе пользователей, которые ещё не настроили
         * категории. resolveTarget работает по in-memory кэшам, поэтому
         * лишних запросов в БД здесь нет.
         */
        SearchTarget target = resolveTarget(input.trim());

        List<ActiveSelectionDto> selections = selectionService.getActiveSelections(userId);
        if (selections.isEmpty()) {
            return List.of();
        }

        List<ActiveSelectionDto> matched = selections.stream()
                .filter(selection -> matches(selection, target))
                .toList();

        log.debug("Совпадений: {}, userId={}", matched.size(), userId);

        // Один банк может совпасть по нескольким категориям — оставляем лучший процент.
        Map<Long, ActiveSelectionDto> bestByBank = new LinkedHashMap<>();
        matched.forEach(selection -> bestByBank.merge(
                selection.bankId(),
                selection,
                (first, second) -> comparePercent(first, second) >= 0 ? first : second));

        return bestByBank.values().stream()
                .map(selection -> new RecommendationDto(
                        selection.bankName(),
                        selection.categoryName(),
                        selection.percent()))
                .sorted(Comparator.comparing(RecommendationDto::percent,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    /*
     * Цель поиска:
     * - MCC: пары банк↔категория из bank_category_mcc (MCC может относиться к нескольким категориям);
     * - магазин: те же пары, но дополнительно сужены категорией магазина (store.category_id),
     *   чтобы развести общий MCC экосистемы (например, 3990 у Яндекса);
     * - текст категории: набор categoryId, общий для всех банков.
     */
    private SearchTarget resolveTarget(String input) {
        if (MccCode.isValid(input)) {
            countSearch("mcc");
            return targetByMccCodes(Set.of(input), Set.of());
        }

        List<Store> stores = storeCatalogService.findByNameOrAlias(input);
        if (!stores.isEmpty()) {
            countSearch("store");
            Set<String> mccCodes = stores.stream()
                    .map(Store::getMccCode)
                    .filter(mccCode -> mccCode != null && !mccCode.isBlank())
                    .map(String::trim)
                    .collect(Collectors.toCollection(LinkedHashSet::new));
            Set<Long> storeCategoryIds = stores.stream()
                    .map(Store::getCategory)
                    .filter(Objects::nonNull)
                    .map(Category::getId)
                    .collect(Collectors.toSet());
            return targetByMccCodes(mccCodes, storeCategoryIds);
        }

        countSearch("category");
        return new SearchTarget(staticCatalogService.findCategoryIds(input),
                Set.of(), false, Set.of());
    }

    /*
     * Увеличивает счётчик поисков нужного типа.
     *
     * counter(...) ищет метр по имени и тегам в реестре и возвращает уже
     * существующий — поэтому создавать счётчики заранее не нужно. Для бота
     * с небольшим QPS накладные расходы на поиск в map незаметны.
     */
    private void countSearch(String type) {
        meterRegistry.counter(SEARCH_COUNTER, "type", type).increment();
    }

    /*
     * Собирает цель поиска по наборам MCC-кодов.
     *
     * Здесь же применяется фильтр по категории магазина. Это важно для кодов
     * вроде 3990, которые банк относит сразу к нескольким категориям:
     * без сужения «Яндекс» мог бы порекомендовать кешбэк на такси вместо
     * маркетплейса. Исключённые банки считаются заранее, чтобы #matches
     * не ходил в справочник на каждую пару.
     *
     * Параметр mccCodes: коды, которые нужно покрыть
     * Параметр categoryFilter: категории магазина; пусто — не сужаем
     */
    private SearchTarget targetByMccCodes(Set<String> mccCodes, Set<Long> categoryFilter) {
        if (mccCodes.isEmpty()) {
            return new SearchTarget(Set.of(), Set.of(), true, Set.of());
        }

        Set<Long> excludedBankIds = staticCatalogService.findExcludedBankIds(mccCodes);
        Set<BankCategoryKey> allowedPairs = staticCatalogService.findPairsByMccCodes(mccCodes).stream()
                .filter(pair -> !excludedBankIds.contains(pair.bankId()))
                .filter(pair -> categoryFilter.isEmpty()
                        || categoryFilter.contains(pair.categoryId()))
                .collect(Collectors.toSet());
        return new SearchTarget(Set.of(), allowedPairs, true, excludedBankIds);
    }

    /*
     * Проверяет, подходит ли выбор пользователя под цель поиска.
     *
     * Основное правило: пара «банк + категория» должна быть в допустимых парах
     * для MCC либо категория должна совпасть по названию. Отдельная ветка —
     * «Все покупки»: она подходит почти всегда, но с двумя оговорками:
     *
     * - для известного MCC банк не должен его исключать;
     * - для текстового запроса текст должен был найти хотя бы одну категорию,
     *       иначе «Все покупки» отвечали бы на любую опечатку.
     */
    private boolean matches(ActiveSelectionDto selection, SearchTarget target) {
        if (target.allowedPairs().contains(new BankCategoryKey(selection.bankId(), selection.categoryId()))
                || target.categoryIds().contains(selection.categoryId())) {
            return true;
        }
        if (!isAllPurchases(selection)) {
            return false;
        }
        if (target.mccKnown()) {
            // Для MCC/магазина «Все покупки» подходит, если банк не исключил этот MCC.
            return !target.excludedBankIds().contains(selection.bankId());
        }
        /*
         * Для текстового запроса точный MCC неизвестен, поэтому «Все покупки» подходит.
         * Но только если текст действительно нашёл хотя бы одну категорию:
         * иначе это опечатка или мусорный ввод, и рекомендаций быть не должно.
         */
        return !target.categoryIds().isEmpty();
    }

    /*
     * Сравнивает проценты, считая null худшим значением.
     *
     * Зачем не BigDecimal#compareTo напрямую: у старых записей процент
     * теоретически может быть null, и Comparator не должен падать.
     * Возвращаем результат в духе Comparator: отрицательное — первый меньше.
     */
    private int comparePercent(ActiveSelectionDto first, ActiveSelectionDto second) {
        if (first.percent() == null) {
            return second.percent() == null ? 0 : -1;
        }
        if (second.percent() == null) {
            return 1;
        }
        return first.percent().compareTo(second.percent());
    }

    /*
     * Является ли выбор категорией «Все покупки».
     *
     * Сравниваем по slug, а не по названию: название банк может
     * переименовать («Все покупки», «На всё»), а slug стабилен и живёт в миграции.
     */
    private boolean isAllPurchases(ActiveSelectionDto selection) {
        return ALL_PURCHASES_SLUG.equals(selection.categorySlug());
    }

    private record SearchTarget(Set<Long> categoryIds,
                                Set<BankCategoryKey> allowedPairs,
                                boolean mccKnown,
                                Set<Long> excludedBankIds) {
    }
}
