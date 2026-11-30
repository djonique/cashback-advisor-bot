package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.domain.Store;
import com.djonique.cashbackadvbot.repository.StoreRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/*
 * Тесты StoreCatalogService: индекс «название/алиас → магазины».
 *
 * Поиск намеренно точный, а не по подстроке: «сам» не должен находить
 * «Самокат». Иначе любой короткий ввод находил бы случайный магазин и
 * рекомендация была бы неверной.
 */
@ExtendWith(MockitoExtension.class)
class StoreCatalogServiceTest {

    @Mock
    private StoreRepository storeRepository;

    @InjectMocks
    private StoreCatalogService service;

    /*
     * Регистр и пробелы не важны: «  ПЯТЁРОЧКА  » и «pYaterochka» находят
     * один и тот же магазин.
     */
    @Test
    void shouldFindByNameAndAliasIgnoringCaseAndSpaces() {
        Store store = store("Пятёрочка", "пятерочка, pyaterochka");
        when(storeRepository.findAllWithCategory()).thenReturn(List.of(store));

        service.loadOnStartup();

        assertThat(service.findByNameOrAlias("  ПЯТЁРОЧКА ")).containsExactly(store);
        assertThat(service.findByNameOrAlias("pYaterochka")).containsExactly(store);
        assertThat(service.findByNameOrAlias("магнит")).isEmpty();
    }

    // Проверка на отсутствие частичного совпадения: «сам» — не «Самокат».
    @Test
    void shouldMatchOnlyFullNameOrAlias_notPartOfName() {
        Store store = store("Самокат", "самокат, samokat");
        when(storeRepository.findAllWithCategory()).thenReturn(List.of(store));

        service.loadOnStartup();

        assertThat(service.findByNameOrAlias("сам")).isEmpty();
        assertThat(service.findByNameOrAlias("самокат")).containsExactly(store);
    }

    /*
     * Один алиас может принадлежать нескольким магазинам. Индекс хранит набор,
     * поэтому оба магазина попадут в ответ.
     */
    @Test
    void shouldReturnAllStoresSharingAlias() {
        Store first = store("Пятёрочка", "пятерочка");
        Store second = store("Магнит", "пятерочка");
        when(storeRepository.findAllWithCategory()).thenReturn(List.of(first, second));

        service.loadOnStartup();

        assertThat(service.findByNameOrAlias("пятерочка")).containsExactly(first, second);
    }

    /*
     * Магазин без алиасов должен находиться по названию, а пустой ввод —
     * ничего не находить (пустой ключ в индекс не попадает).
     */
    @Test
    void shouldLoadStoreWithoutAliases() {
        Store store = store("Самокат", null);
        when(storeRepository.findAllWithCategory()).thenReturn(List.of(store));

        service.loadOnStartup();

        assertThat(service.findByNameOrAlias("самокат")).containsExactly(store);
        assertThat(service.findByNameOrAlias("")).isEmpty();
    }

    /*
     * Пустая таблица — валидный каталог. Сервис не должен падать и обязан
     * отвечать пустым списком на любой запрос.
     */
    @Test
    void shouldLoadCatalogOnStartup() {
        when(storeRepository.findAllWithCategory()).thenReturn(List.of());

        service.loadOnStartup();

        verify(storeRepository).findAllWithCategory();
        assertThat(service.findByNameOrAlias("любой")).isEmpty();
    }

    // Собирает магазин с названием, алиасами и фиксированным MCC.
    private Store store(String name, String aliases) {
        Store store = new Store();
        store.setName(name);
        store.setAliases(aliases);
        store.setMccCode("5411");
        return store;
    }
}
