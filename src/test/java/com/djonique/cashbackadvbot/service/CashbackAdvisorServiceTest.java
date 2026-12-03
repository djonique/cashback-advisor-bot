package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.domain.Category;
import com.djonique.cashbackadvbot.domain.Store;
import com.djonique.cashbackadvbot.dto.ActiveSelectionDto;
import com.djonique.cashbackadvbot.dto.BankCategoryKey;
import com.djonique.cashbackadvbot.dto.RecommendationDto;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/*
 * Тесты CashbackAdvisorService — ядра рекомендаций.
 *
 * Алгоритм отвечает на вопрос «какой картой платить», и почти каждая ошибка
 * здесь видна пользователю как неверный совет. Поэтому тесты разбиты по
 * веткам принятия решения:
 *
 * - MCC-код: пара «банк ↔ категория» должна совпасть с выбором пользователя,
 *       а исключения банка — отсечь ложное совпадение;
 * - «Все покупки»: фолбэк, когда у MCC нет категории, но банк его принимает;
 * - поиск по названию магазина или категории;
 * - свёртка результатов: один банк — одна строка с лучшим процентом.
 *
 * Внешние справочники подменяются моками: тест проверяет логику сопоставления,
 * а не содержимое таблиц (для этого есть интеграционные тесты).
 */
@ExtendWith(MockitoExtension.class)
class CashbackAdvisorServiceTest {

    private static final String MCC = "5411";

    @Mock
    private SelectionService selectionService;

    @Mock
    private StoreCatalogService storeCatalogService;

    @Mock
    private StaticCatalogService staticCatalogService;

    /*
     * Настоящий реестр вместо мока: счётчики — это состояние, и проверять
     * их удобнее реальным SimpleMeterRegistry, а не заглушкой, которая
     * возвращает null из counter(...).
     */
    @Spy
    private MeterRegistry meterRegistry = new SimpleMeterRegistry();

    @InjectMocks
    private CashbackAdvisorService service;

    /*
     * MCC относится к категории другого банка — советовать нечего.
     * Это базовая проверка ключа сопоставления: совпадать должны оба id.
     */
    @Test
    void shouldNotRecommend_whenMccBelongsToAnotherBank() {
        when(selectionService.getActiveSelections(1L))
                .thenReturn(List.of(selection(1L, 10L, "5")));
        when(staticCatalogService.findPairsByMccCodes(Set.of(MCC)))
                .thenReturn(Set.of(pair(2L, 10L)));
        when(staticCatalogService.findExcludedBankIds(Set.of(MCC)))
                .thenReturn(Set.of());

        List<RecommendationDto> result = service.recommend(1L, MCC);

        assertThat(result).isEmpty();
    }

    /*
     * «Счастливый путь» для MCC: банк и категория совпали, в ответ попадают
     * название банка, категории и процент пользователя.
     */
    @Test
    void shouldRecommend_whenBankAndCategoryMatch() {
        when(selectionService.getActiveSelections(1L))
                .thenReturn(List.of(selection(1L, 10L, "5")));
        when(staticCatalogService.findPairsByMccCodes(Set.of(MCC)))
                .thenReturn(Set.of(pair(1L, 10L)));
        when(staticCatalogService.findExcludedBankIds(Set.of(MCC)))
                .thenReturn(Set.of());

        List<RecommendationDto> result = service.recommend(1L, MCC);

        assertThat(result).singleElement()
                .satisfies(recommendation -> {
                    assertThat(recommendation.bankName()).isEqualTo("Bank1");
                    assertThat(recommendation.categoryName()).isEqualTo("Category10");
                    assertThat(recommendation.percent()).isEqualByComparingTo("5");
                });
    }

    /*
     * Банк исключил этот MCC из кешбэка — даже при совпадении категории
     * рекомендация запрещена. Без этой проверки пользователь получил бы
     * обещанный процент, который банк не начислит.
     */
    @Test
    void shouldNotRecommend_whenMccExcludedForBank() {
        when(selectionService.getActiveSelections(1L))
                .thenReturn(List.of(selection(1L, 10L, "5")));
        when(staticCatalogService.findPairsByMccCodes(Set.of(MCC)))
                .thenReturn(Set.of(pair(1L, 10L)));
        when(staticCatalogService.findExcludedBankIds(Set.of(MCC)))
                .thenReturn(Set.of(1L));

        List<RecommendationDto> result = service.recommend(1L, MCC);

        assertThat(result).isEmpty();
    }

    /*
     * У MCC нет привязки к категории, но у банка выбраны «Все покупки» и он
     * не исключил код — это и есть сценарий фолбэка, ради которого существует
     * категория all_purchases.
     */
    @Test
    void shouldRecommendAllPurchases_whenMccIsNotExcluded() {
        when(selectionService.getActiveSelections(1L))
                .thenReturn(List.of(allPurchases(1L, "5")));
        when(staticCatalogService.findPairsByMccCodes(Set.of(MCC)))
                .thenReturn(Set.of());
        when(staticCatalogService.findExcludedBankIds(Set.of(MCC)))
                .thenReturn(Set.of());

        List<RecommendationDto> result = service.recommend(1L, MCC);

        assertThat(result).singleElement()
                .satisfies(recommendation -> {
                    assertThat(recommendation.bankName()).isEqualTo("Bank1");
                    assertThat(recommendation.categoryName()).isEqualTo("Все покупки");
                    assertThat(recommendation.percent()).isEqualByComparingTo("5");
                });
    }

    /*
     * Фолбэк «Все покупки» тоже подчиняется исключениям банка: если MCC
     * исключён, общая ставка на него не действует.
     */
    @Test
    void shouldNotRecommendAllPurchases_whenMccExcludedForBank() {
        when(selectionService.getActiveSelections(1L))
                .thenReturn(List.of(allPurchases(1L, "5")));
        when(staticCatalogService.findPairsByMccCodes(Set.of(MCC)))
                .thenReturn(Set.of());
        when(staticCatalogService.findExcludedBankIds(Set.of(MCC)))
                .thenReturn(Set.of(1L));

        List<RecommendationDto> result = service.recommend(1L, MCC);

        assertThat(result).isEmpty();
    }

    /*
     * У банка есть и категория (3%), и «Все покупки» (7%). Пользователю нужен
     * лучший вариант, поэтому остаётся «Все покупки» — 7% выгоднее.
     */
    @Test
    void shouldKeepAllPurchases_whenItsPercentIsHigherThanCategoryPercent() {
        when(selectionService.getActiveSelections(1L))
                .thenReturn(List.of(
                        selection(1L, 10L, "3"),
                        allPurchases(1L, "7")));
        when(staticCatalogService.findPairsByMccCodes(Set.of(MCC)))
                .thenReturn(Set.of(pair(1L, 10L)));
        when(staticCatalogService.findExcludedBankIds(Set.of(MCC)))
                .thenReturn(Set.of());

        List<RecommendationDto> result = service.recommend(1L, MCC);

        assertThat(result).singleElement()
                .satisfies(recommendation -> {
                    assertThat(recommendation.categoryName()).isEqualTo("Все покупки");
                    assertThat(recommendation.percent()).isEqualByComparingTo("7");
                });
    }

    /*
     * Поиск по названию магазина: магазин найден, но у его MCC нет
     * категорийной привязки — срабатывает фолбэк «Все покупки».
     */
    @Test
    void shouldRecommendAllPurchases_whenStoreMccHasNoCategoryMapping() {
        when(selectionService.getActiveSelections(1L))
                .thenReturn(List.of(allPurchases(1L, "5")));
        Store store = new Store();
        store.setName("Пятёрочка");
        store.setMccCode(MCC);
        when(storeCatalogService.findByNameOrAlias(anyString()))
                .thenReturn(List.of(store));
        when(staticCatalogService.findPairsByMccCodes(Set.of(MCC)))
                .thenReturn(Set.of());
        when(staticCatalogService.findExcludedBankIds(Set.of(MCC)))
                .thenReturn(Set.of());

        List<RecommendationDto> result = service.recommend(1L, "пятёрочка");

        assertThat(result).singleElement()
                .satisfies(recommendation -> {
                    assertThat(recommendation.categoryName()).isEqualTo("Все покупки");
                    assertThat(recommendation.percent()).isEqualByComparingTo("5");
                });
    }

    /*
     * Поиск по категории: результаты сортируются по проценту по убыванию,
     * чтобы самая выгодная карта была первой. Порядок — часть контракта ответа.
     */
    @Test
    void shouldSortByPercentDescending_whenSearchingByCategory() {
        when(selectionService.getActiveSelections(1L))
                .thenReturn(List.of(
                        selection(1L, 10L, "3"),
                        selection(2L, 10L, "10"),
                        selection(3L, 10L, "7")));
        when(staticCatalogService.findCategoryIds("category"))
                .thenReturn(Set.of(10L));

        List<RecommendationDto> result = service.recommend(1L, "category");

        assertThat(result)
                .extracting(RecommendationDto::percent)
                .containsExactly(new BigDecimal("10"), new BigDecimal("7"), new BigDecimal("3"));
    }

    /*
     * Один банк может попасть в выдачу несколько раз — по разным категориям.
     * Свёртка оставляет только лучший процент, иначе пользователь увидел бы
     * один и тот же банк дважды и не понял, какой вариант выбрать.
     */
    @Test
    void shouldKeepOnlyBestPercent_whenSameBankMatchesSeveralCategories() {
        when(selectionService.getActiveSelections(1L))
                .thenReturn(List.of(
                        selection(1L, 10L, "3"),
                        selection(1L, 20L, "7")));
        when(staticCatalogService.findCategoryIds("category"))
                .thenReturn(Set.of(10L, 20L));

        List<RecommendationDto> result = service.recommend(1L, "category");

        assertThat(result).singleElement()
                .satisfies(recommendation -> {
                    assertThat(recommendation.bankName()).isEqualTo("Bank1");
                    assertThat(recommendation.categoryName()).isEqualTo("Category20");
                    assertThat(recommendation.percent()).isEqualByComparingTo("7");
                });
    }

    /*
     * Название магазина превращается в MCC, и дальше работает обычное
     * сопоставление по коду. Это основной путь для пользователя: он вводит
     * «Пятёрочка», а не «5411».
     */
    @Test
    void shouldRecommendByStoreMcc_whenStoreFound() {
        when(selectionService.getActiveSelections(1L))
                .thenReturn(List.of(selection(1L, 10L, "5")));
        Store store = new Store();
        store.setName("Пятёрочка");
        store.setMccCode(MCC);
        when(storeCatalogService.findByNameOrAlias(anyString()))
                .thenReturn(List.of(store));
        when(staticCatalogService.findPairsByMccCodes(Set.of(MCC)))
                .thenReturn(Set.of(pair(1L, 10L)));
        when(staticCatalogService.findExcludedBankIds(Set.of(MCC)))
                .thenReturn(Set.of());

        List<RecommendationDto> result = service.recommend(1L, "пятёрочка");

        assertThat(result).singleElement()
                .satisfies(recommendation -> {
                    assertThat(recommendation.bankName()).isEqualTo("Bank1");
                    assertThat(recommendation.percent()).isEqualByComparingTo("5");
                });
    }

    /*
     * Один MCC обслуживает несколько категорий (например, 3990 — и «Такси»,
     * и что-то ещё). Если у магазина известна категория, она сужает выбор,
     * чтобы советовали именно «Такси», а не случайную соседнюю категорию.
     */
    @Test
    void shouldNarrowByStoreCategory_whenMccIsSharedBySeveralCategories() {
        when(selectionService.getActiveSelections(1L))
                .thenReturn(List.of(
                        selection(1L, 10L, "5"),
                        selection(1L, 20L, "3")));
        Category taxi = new Category();
        taxi.setId(20L);
        taxi.setName("Такси");
        Store store = new Store();
        store.setName("Яндекс Такси");
        store.setMccCode("3990");
        store.setCategory(taxi);
        when(storeCatalogService.findByNameOrAlias(anyString()))
                .thenReturn(List.of(store));
        when(staticCatalogService.findPairsByMccCodes(Set.of("3990")))
                .thenReturn(Set.of(pair(1L, 10L), pair(1L, 20L)));
        when(staticCatalogService.findExcludedBankIds(Set.of("3990")))
                .thenReturn(Set.of());

        List<RecommendationDto> result = service.recommend(1L, "яндекс такси");

        assertThat(result).singleElement()
                .satisfies(recommendation -> {
                    assertThat(recommendation.categoryName()).isEqualTo("Category20");
                    assertThat(recommendation.percent()).isEqualByComparingTo("3");
                });
    }

    /*
     * У магазина есть категория, но MCC не привязан ни к одной категории банка.
     * Сужать нечем и фолбэка «Все покупки» нет — честный пустой ответ вместо
     * выдуманной рекомендации.
     */
    @Test
    void shouldNotMatchStoreCategory_whenStoreMccHasNoCategoryMapping() {
        when(selectionService.getActiveSelections(1L))
                .thenReturn(List.of(selection(1L, 10L, "5")));
        Category storeCategory = new Category();
        storeCategory.setId(10L);
        storeCategory.setName("Супермаркеты");
        Store store = new Store();
        store.setName("Пятёрочка");
        store.setMccCode(MCC);
        store.setCategory(storeCategory);
        when(storeCatalogService.findByNameOrAlias(anyString()))
                .thenReturn(List.of(store));
        when(staticCatalogService.findPairsByMccCodes(Set.of(MCC)))
                .thenReturn(Set.of());
        when(staticCatalogService.findExcludedBankIds(Set.of(MCC)))
                .thenReturn(Set.of());

        List<RecommendationDto> result = service.recommend(1L, "пятёрочка");

        assertThat(result).isEmpty();
    }

    /*
     * Поиск по названию категории («продукты»): в выдачу попадают и точные
     * совпадения категории, и «Все покупки» других банков — общая ставка
     * тоже применима к покупке.
     */
    @Test
    void shouldRecommendAllPurchases_whenSearchingByCategoryName() {
        when(selectionService.getActiveSelections(1L))
                .thenReturn(List.of(
                        selection(1L, 10L, "5"),
                        allPurchases(2L, "1")));
        when(storeCatalogService.findByNameOrAlias(anyString()))
                .thenReturn(List.of());
        when(staticCatalogService.findCategoryIds("продукты"))
                .thenReturn(Set.of(10L));

        List<RecommendationDto> result = service.recommend(1L, "продукты");

        assertThat(result)
                .extracting(RecommendationDto::categoryName)
                .containsExactly("Category10", "Все покупки");
    }

    /*
     * Текст не совпал ни с магазином, ни с категорией. Даже наличие
     * «Все покупки» не даёт права советовать: непонятный запрос — пустой ответ.
     */
    @Test
    void shouldNotRecommendAnything_whenTextMatchesNoStoreAndNoCategory() {
        when(selectionService.getActiveSelections(1L))
                .thenReturn(List.of(allPurchases(1L, "5")));
        when(storeCatalogService.findByNameOrAlias(anyString()))
                .thenReturn(List.of());
        when(staticCatalogService.findCategoryIds("ААААААА"))
                .thenReturn(Set.of());

        List<RecommendationDto> result = service.recommend(1L, "ААААААА");

        assertThat(result).isEmpty();
    }

    /*
     * Спецсимволы SQL (%, _) не должны трактоваться как
     * шаблоны поиска. Текст передаётся в справочник как есть — без экранирования
     * на уровне сервиса, потому что сравнение там точное.
     */
    @Test
    void shouldPassSpecialCharactersToCategoryLookup() {
        when(selectionService.getActiveSelections(1L))
                .thenReturn(List.of(selection(1L, 10L, "5")));
        when(storeCatalogService.findByNameOrAlias(anyString()))
                .thenReturn(List.of());
        when(staticCatalogService.findCategoryIds("50%_!"))
                .thenReturn(Set.of());

        assertThat(service.recommend(1L, "50%_!")).isEmpty();

        verify(staticCatalogService).findCategoryIds("50%_!");
    }

    /*
     * Поиск магазина точный, а не по подстроке: «сам» не равно «Самокат».
     * Это защищает от ложных советов по обрывкам названий.
     */
    @Test
    void shouldNotMatchStore_whenCatalogHasNoExactMatch() {
        when(selectionService.getActiveSelections(1L))
                .thenReturn(List.of(allPurchases(1L, "5")));
        /*
         * Каталог отдаёт только точные совпадения по названию/алиасу:
         * «сам» не равен «Самокат», поэтому поиск уходит в категории.
         */
        when(storeCatalogService.findByNameOrAlias("сам"))
                .thenReturn(List.of());
        when(staticCatalogService.findCategoryIds("сам"))
                .thenReturn(Set.of());

        assertThat(service.recommend(1L, "сам")).isEmpty();
    }

    /*
     * Алиас магазина ищется без учёта регистра: «ПАПА ДЖОНС» находит
     * «Papa John’s» через алиас, и рекомендация строится по его MCC.
     */
    @Test
    void shouldMatchStoreByAliasCaseInsensitively() {
        when(selectionService.getActiveSelections(1L))
                .thenReturn(List.of(selection(1L, 10L, "5")));
        Store store = new Store();
        store.setName("Papa John’s");
        store.setAliases("папа джонс, papa johns");
        store.setMccCode("5814");
        when(storeCatalogService.findByNameOrAlias(anyString()))
                .thenReturn(List.of(store));
        when(staticCatalogService.findPairsByMccCodes(Set.of("5814")))
                .thenReturn(Set.of(pair(1L, 10L)));
        when(staticCatalogService.findExcludedBankIds(Set.of("5814")))
                .thenReturn(Set.of());

        List<RecommendationDto> result = service.recommend(1L, "ПАПА ДЖОНС");

        assertThat(result).singleElement()
                .satisfies(recommendation -> {
                    assertThat(recommendation.bankName()).isEqualTo("Bank1");
                    assertThat(recommendation.percent()).isEqualByComparingTo("5");
                });
    }

    /*
     * Бизнес-метрика: каждый непустой запрос увеличивает ровно один счётчик
     * в зависимости от типа ввода. Проверяем все три ветки, чтобы случайное
     * переупорядочивание условий в resolveTarget не осталось незамеченным.
     */
    @Test
    void shouldCountMccSearch() {
        when(selectionService.getActiveSelections(1L)).thenReturn(List.of());

        service.recommend(1L, MCC);

        assertThat(counter("mcc")).isEqualTo(1.0);
        assertThat(counter("store")).isZero();
        assertThat(counter("category")).isZero();
    }

    @Test
    void shouldCountStoreSearch() {
        Store store = new Store();
        store.setName("Пятёрочка");
        store.setMccCode(MCC);
        when(storeCatalogService.findByNameOrAlias("пятёрочка")).thenReturn(List.of(store));
        when(selectionService.getActiveSelections(1L)).thenReturn(List.of());

        service.recommend(1L, "пятёрочка");

        assertThat(counter("store")).isEqualTo(1.0);
        assertThat(counter("mcc")).isZero();
        assertThat(counter("category")).isZero();
    }

    @Test
    void shouldCountCategorySearch() {
        when(storeCatalogService.findByNameOrAlias("продукты")).thenReturn(List.of());
        when(selectionService.getActiveSelections(1L)).thenReturn(List.of());

        service.recommend(1L, "продукты");

        assertThat(counter("category")).isEqualTo(1.0);
        assertThat(counter("mcc")).isZero();
        assertThat(counter("store")).isZero();
    }

    /*
     * Пустой ввод — не поиск: пользователь мог случайно отправить пробел.
     * Счётчик не должен раздуваться от таких сообщений.
     */
    @Test
    void shouldNotCountBlankSearch() {
        service.recommend(1L, "   ");

        assertThat(counter("mcc")).isZero();
        assertThat(counter("store")).isZero();
        assertThat(counter("category")).isZero();
    }

    // Читает накопленное значение счётчика по типу поиска.
    private double counter(String type) {
        return meterRegistry.counter("cashback_search_total", "type", type).count();
    }

    // Собирает ключ «банк + категория» для мока MCC-справочника.
    private BankCategoryKey pair(Long bankId, Long categoryId) {
        return new BankCategoryKey(bankId, categoryId);
    }

    // Собирает выбор пользователя по конкретной категории.
    private ActiveSelectionDto selection(Long bankId, Long categoryId, String percent) {
        return new ActiveSelectionDto(
                bankId,
                "Bank" + bankId,
                categoryId,
                "category" + categoryId,
                "Category" + categoryId,
                new BigDecimal(percent));
    }

    // Собирает выбор «Все покупки» — категорию с фиксированным id 100.
    private ActiveSelectionDto allPurchases(Long bankId, String percent) {
        return new ActiveSelectionDto(
                bankId,
                "Bank" + bankId,
                100L,
                "all_purchases",
                "Все покупки",
                new BigDecimal(percent));
    }
}
