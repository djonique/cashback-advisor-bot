package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.domain.AppUser;
import com.djonique.cashbackadvbot.domain.Bank;
import com.djonique.cashbackadvbot.domain.Category;
import com.djonique.cashbackadvbot.domain.UserBankSelection;
import com.djonique.cashbackadvbot.dto.SelectionInput;
import com.djonique.cashbackadvbot.exception.ValidationException;
import com.djonique.cashbackadvbot.repository.UserBankSelectionRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/*
 * Тесты SelectionService: валидация и атомарная замена выборов банка.
 *
 * Смысл replaceSelection — «текущее состояние банка равно этому списку».
 * Поэтому здесь проверяются обе половины: невалидный ввод не должен ничего
 * менять, а валидный — сначала удалить старые строки, затем вставить новые
 * в рамках одной транзакции.
 */
@ExtendWith(MockitoExtension.class)
class SelectionServiceTest {

    @Mock
    private UserBankSelectionRepository userBankSelectionRepository;

    @Mock
    private BankCatalogService bankCatalogService;

    @Mock
    private EntityManager entityManager;

    @Mock
    private TimeZoneService timeZoneService;

    @InjectMocks
    private SelectionService selectionService;

    /*
     * Фиксируем текущий месяц пользователя. Иначе тест зависел бы от реальной
     * даты запуска и падал бы в полночь на границе месяца.
     */
    @BeforeEach
    void setUp() {
        /*
         * Месяц считается в зоне пользователя — в тестах фиксируем его,
         * чтобы проверки не зависели от реальной даты запуска.
         */
        lenient().when(timeZoneService.currentMonth(anyLong())).thenReturn("2026-11");
    }

    /*
     * Пустой список — это осознанное «убрать все категории банка», а не ошибка.
     * Поэтому удаляем старые строки и ничего не вставляем.
     */
    @Test
    void shouldDeleteSelection_whenItemsAreEmpty() {
        selectionService.replaceSelection(1L, 2L, List.of());

        verify(userBankSelectionRepository).deleteSelection(eq(1L), eq(2L), anyString());
        verify(userBankSelectionRepository, never()).saveAll(any());
    }

    /*
     * Ноль процентов недопустим: такая категория бессмысленна и только
     * засоряла бы рекомендации. Проверка идёт до обращения к БД.
     */
    @Test
    void shouldRejectSelection_whenPercentIsInvalid() {
        assertThatThrownBy(() -> selectionService.replaceSelection(
                1L, 2L, List.of(new SelectionInput(3L, BigDecimal.ZERO))))
                .isInstanceOf(ValidationException.class);

        verifyNoInteractions(userBankSelectionRepository);
    }

    /*
     * Категория должна принадлежать выбранному банку. Иначе пользователь мог бы
     * через подделанный callback сохранить категорию чужого банка.
     */
    @Test
    void shouldRejectSelection_whenCategoryDoesNotBelongToBank() {
        when(bankCatalogService.categoryIdsOfBank(2L)).thenReturn(Set.of(3L));

        assertThatThrownBy(() -> selectionService.replaceSelection(
                1L, 2L, List.of(new SelectionInput(4L, new BigDecimal("5")))))
                .isInstanceOf(ValidationException.class);

        verify(userBankSelectionRepository, never()).deleteSelection(any(), any(), any());
    }

    /*
     * Успешный путь: старые строки удалены, новые сохранены с ссылками на
     * сущности и месяцем пользователя. getReference используется, чтобы
     * не делать лишних SELECT — нам нужны только id.
     */
    @Test
    void shouldReplaceSelection_whenInputIsValid() {
        when(bankCatalogService.categoryIdsOfBank(2L)).thenReturn(Set.of(3L));

        AppUser user = new AppUser();
        user.setId(1L);
        Bank bank = new Bank();
        bank.setId(2L);
        Category category = new Category();
        category.setId(3L);

        when(entityManager.getReference(Bank.class, 2L)).thenReturn(bank);
        when(entityManager.getReference(AppUser.class, 1L)).thenReturn(user);
        when(entityManager.getReference(Category.class, 3L)).thenReturn(category);

        selectionService.replaceSelection(1L, 2L,
                List.of(new SelectionInput(3L, new BigDecimal("5"))));

        verify(userBankSelectionRepository).deleteSelection(eq(1L), eq(2L), anyString());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<UserBankSelection>> captor = ArgumentCaptor.forClass(List.class);
        verify(userBankSelectionRepository).saveAll(captor.capture());

        assertThat(captor.getValue()).singleElement()
                .satisfies(selection -> {
                    assertThat(selection.getUser()).isSameAs(user);
                    assertThat(selection.getBank()).isSameAs(bank);
                    assertThat(selection.getCategory()).isSameAs(category);
                    assertThat(selection.getYearMonth()).isEqualTo("2026-11");
                    assertThat(selection.getCashbackPercent()).isEqualByComparingTo("5");
                });
    }
}
