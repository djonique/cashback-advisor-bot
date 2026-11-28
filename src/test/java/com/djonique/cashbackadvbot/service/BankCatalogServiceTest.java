package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.domain.Bank;
import com.djonique.cashbackadvbot.domain.BankCategory;
import com.djonique.cashbackadvbot.domain.Category;
import com.djonique.cashbackadvbot.dto.BankCategoryDto;
import com.djonique.cashbackadvbot.dto.BankDto;
import com.djonique.cashbackadvbot.repository.BankCategoryRepository;
import com.djonique.cashbackadvbot.repository.BankRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BankCatalogServiceTest {

    @Mock
    private BankRepository bankRepository;

    @Mock
    private BankCategoryRepository bankCategoryRepository;

    @InjectMocks
    private BankCatalogService service;

    @Test
    void shouldServeCatalogsFromWarmedCacheWithoutDatabaseCalls() {
        Bank sber = bank(1L);
        Bank tbank = bank(2L);
        when(bankRepository.findAllByOrderByDisplayOrderAsc())
                .thenReturn(List.of(sber, tbank));
        when(bankCategoryRepository.findAllWithRefs()).thenReturn(List.of(
                bankCategory(sber, category(10L, "supermarket", "Супермаркеты"), null),
                bankCategory(sber, category(11L, "pharmacy", "Аптеки"), "Здоровье"),
                bankCategory(tbank, category(10L, "supermarket", "Супермаркеты"), null)));

        service.warmUpCache();

        assertThat(service.getBankCategories(1L))
                .extracting(BankCategoryDto::slug)
                .containsExactly("supermarket", "pharmacy");
        assertThat(service.getBankCategories(1L))
                .extracting(BankCategoryDto::displayName)
                .containsExactly("Супермаркеты", "Здоровье");
        assertThat(service.getBankCategories(2L)).hasSize(1);
        assertThat(service.getBankCategories(99L)).isEmpty();
        assertThat(service.getBankCategories(null)).isEmpty();

        assertThat(service.getBanksOrdered())
                .extracting(BankDto::id)
                .containsExactly(1L, 2L);
        assertThat(service.isBankMissing(1L)).isFalse();
        assertThat(service.isBankMissing(99L)).isTrue();
        assertThat(service.isBankMissing(null)).isTrue();

        // Повторные вызовы уже не ходят в БД.
        verify(bankRepository, times(1)).findAllByOrderByDisplayOrderAsc();
        verifyNoMoreInteractions(bankRepository);
        verify(bankCategoryRepository, times(1)).findAllWithRefs();
        verifyNoMoreInteractions(bankCategoryRepository);
    }

    /*
     * Переключение категории в мастере и сохранение настроек проверяют
     * принадлежность по кэшу: отдельного запроса в bank_category нет.
     */
    @Test
    void shouldAnswerCategoryMembershipFromCacheWithoutDatabaseCalls() {
        Bank sber = bank(1L);
        when(bankRepository.findAllByOrderByDisplayOrderAsc()).thenReturn(List.of(sber));
        when(bankCategoryRepository.findAllWithRefs()).thenReturn(List.of(
                bankCategory(sber, category(10L, "supermarket", "Супермаркеты"), null)));

        service.warmUpCache();

        assertThat(service.categoryBelongsToBank(1L, 10L)).isTrue();
        assertThat(service.categoryBelongsToBank(1L, 99L)).isFalse();
        assertThat(service.categoryBelongsToBank(null, 10L)).isFalse();
        assertThat(service.categoryBelongsToBank(1L, null)).isFalse();
        assertThat(service.categoryIdsOfBank(1L)).containsExactly(10L);
        assertThat(service.categoryIdsOfBank(99L)).isEmpty();
        assertThat(service.categoryIdsOfBank(null)).isEmpty();

        verify(bankCategoryRepository, times(1)).findAllWithRefs();
        verifyNoMoreInteractions(bankCategoryRepository);
    }

    private Bank bank(Long id) {
        Bank bank = new Bank();
        bank.setId(id);
        return bank;
    }

    private Category category(Long id, String slug, String name) {
        Category category = new Category();
        category.setId(id);
        category.setSlug(slug);
        category.setName(name);
        return category;
    }

    private BankCategory bankCategory(Bank bank, Category category, String localName) {
        BankCategory bankCategory = new BankCategory();
        bankCategory.setBank(bank);
        bankCategory.setCategory(category);
        bankCategory.setLocalName(localName);
        return bankCategory;
    }
}
