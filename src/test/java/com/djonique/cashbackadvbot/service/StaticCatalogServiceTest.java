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

    private void stubEmptyMccCatalog() {
        when(bankCategoryMccRepository.findAllWithRefs()).thenReturn(List.of());
        when(bankExcludedMccRepository.findAllWithBank()).thenReturn(List.of());
    }

    private Category category(Long id, String name) {
        Category category = new Category();
        category.setId(id);
        category.setSlug("category" + id);
        category.setName(name);
        return category;
    }

    private CategoryAlias alias(String value) {
        CategoryAlias alias = new CategoryAlias();
        alias.setAlias(value);
        return alias;
    }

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

    private BankExcludedMcc excluded(String mccCode, Long bankId) {
        Bank bank = new Bank();
        bank.setId(bankId);

        BankExcludedMcc excluded = new BankExcludedMcc();
        excluded.setBank(bank);
        excluded.setMccCode(mccCode);
        return excluded;
    }
}
