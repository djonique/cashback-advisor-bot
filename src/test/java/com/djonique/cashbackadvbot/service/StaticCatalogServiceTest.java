package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.domain.Bank;
import com.djonique.cashbackadvbot.domain.BankCategory;
import com.djonique.cashbackadvbot.domain.BankCategoryMcc;
import com.djonique.cashbackadvbot.domain.BankExcludedMcc;
import com.djonique.cashbackadvbot.domain.Category;
import com.djonique.cashbackadvbot.domain.CategoryAlias;
import com.djonique.cashbackadvbot.dto.BankCategoryKey;
import com.djonique.cashbackadvbot.repository.BankCategoryMccRepository;
import com.djonique.cashbackadvbot.repository.BankExcludedMccRepository;
import com.djonique.cashbackadvbot.repository.CategoryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/*
 * Тесты StaticCatalogService: индексы поиска по категориям и MCC.
 *
 * Проверяются три индекса, которые строятся один раз при старте:
 * «название/алиас → категории», «MCC → пары банк↔категория» и
 * «MCC → исключённые банки». После прогрева поиск не делает запросов в БД.
 */
@ExtendWith(MockitoExtension.class)
class StaticCatalogServiceTest {

    private static final String MCC = "5411";

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private BankCategoryMccRepository bankCategoryMccRepository;

    @Mock
    private BankExcludedMccRepository bankExcludedMccRepository;

    @InjectMocks
    private StaticCatalogService service;

    /*
     * Поиск по названию и алиасу не зависит от регистра и пробелов.
     * Короткий фрагмент («па») не должен находить категорию — сравнение точное.
     */
    @Test
    void shouldResolveCategoriesByNameAndAliasIgnoringCaseAndSpaces() {
        Category supermarkets = category(10L, "Супермаркеты");
        supermarkets.setAliases(List.of(alias("продукты"), alias("магазины")));
        when(categoryRepository.findAllWithAliases()).thenReturn(List.of(supermarkets));
        stubEmptyMccCatalog();

        service.warmUpCache();

        assertThat(service.findCategoryIds("Супермаркеты")).containsExactly(10L);
        assertThat(service.findCategoryIds("  ПРОДУКТЫ ")).containsExactly(10L);
        assertThat(service.findCategoryIds("магазины")).containsExactly(10L);
        assertThat(service.findCategoryIds("па")).isEmpty();
        assertThat(service.findCategoryIds(null)).isEmpty();
    }

    /*
     * Один алиас может ссылаться на несколько категорий — индекс хранит набор,
     * и обе категории должны вернуться.
     */
    @Test
    void shouldMergeSeveralCategoriesForSameAlias() {
        Category first = category(10L, "Супермаркеты");
        Category second = category(20L, "Продукты");
        first.setAliases(List.of(alias("еда")));
        second.setAliases(List.of(alias("еда")));
        when(categoryRepository.findAllWithAliases()).thenReturn(List.of(first, second));
        stubEmptyMccCatalog();

        service.warmUpCache();

        assertThat(service.findCategoryIds("еда")).containsExactlyInAnyOrder(10L, 20L);
    }

    /*
     * MCC-индексы: один код может вести к нескольким парам банк↔категория,
     * а исключения банков хранятся отдельно. Пустой или null набор
     * кодов — пустой результат без обращения к индексу.
     */
    @Test
    void shouldBuildMccPairsAndExclusionsFromWarmedCache() {
        when(categoryRepository.findAllWithAliases()).thenReturn(List.of());
        when(bankCategoryMccRepository.findAllWithRefs()).thenReturn(List.of(
                mcc(MCC, 1L, 10L),
                mcc(MCC, 2L, 10L),
                mcc("3990", 1L, 20L)));
        when(bankExcludedMccRepository.findAllWithBank()).thenReturn(List.of(
                excluded(MCC, 2L)));

        service.warmUpCache();

        assertThat(service.findPairsByMccCodes(Set.of(MCC)))
                .containsExactlyInAnyOrder(new BankCategoryKey(1L, 10L), new BankCategoryKey(2L, 10L));
        assertThat(service.findPairsByMccCodes(Set.of("3990")))
                .containsExactly(new BankCategoryKey(1L, 20L));
        assertThat(service.findExcludedBankIds(Set.of(MCC))).containsExactly(2L);
        assertThat(service.findExcludedBankIds(Set.of("3990"))).isEmpty();
        assertThat(service.findPairsByMccCodes(Set.of())).isEmpty();
        assertThat(service.findExcludedBankIds(null)).isEmpty();
    }

    // Заглушка для тестов, которым важны только категории: MCC-таблицы пустые.
    private void stubEmptyMccCatalog() {
        when(bankCategoryMccRepository.findAllWithRefs()).thenReturn(List.of());
        when(bankExcludedMccRepository.findAllWithBank()).thenReturn(List.of());
    }

    // Собирает категорию с id, slug и названием.
    private Category category(Long id, String name) {
        Category category = new Category();
        category.setId(id);
        category.setSlug("category" + id);
        category.setName(name);
        return category;
    }

    // Собирает алиас категории.
    private CategoryAlias alias(String value) {
        CategoryAlias alias = new CategoryAlias();
        alias.setAlias(value);
        return alias;
    }

    // Собирает запись «MCC относится к паре банк↔категория».
    private BankCategoryMcc mcc(String mccCode, Long bankId, Long categoryId) {
        Bank bank = new Bank();
        bank.setId(bankId);

        BankCategory bankCategory = new BankCategory();
        bankCategory.setBank(bank);
        bankCategory.setCategory(category(categoryId, "Category" + categoryId));

        BankCategoryMcc mcc = new BankCategoryMcc();
        mcc.setBankCategory(bankCategory);
        mcc.setMccCode(mccCode);
        return mcc;
    }

    // Собирает запись «банк исключил MCC из кешбэка».
    private BankExcludedMcc excluded(String mccCode, Long bankId) {
        Bank bank = new Bank();
        bank.setId(bankId);

        BankExcludedMcc excluded = new BankExcludedMcc();
        excluded.setBank(bank);
        excluded.setMccCode(mccCode);
        return excluded;
    }
}
