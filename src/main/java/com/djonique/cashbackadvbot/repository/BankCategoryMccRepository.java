package com.djonique.cashbackadvbot.repository;

import com.djonique.cashbackadvbot.domain.BankCategoryMcc;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

/*
 * Доступ к справочнику MCC-кодов по банкам и категориям.
 *
 * Отдельных методов поиска здесь нет намеренно: после прогрева кэша поиск по MCC
 * идёт по Map в StaticCatalogService, а не запросом на каждое
 * сообщение пользователя.
 */
@Repository
public interface BankCategoryMccRepository extends JpaRepository<BankCategoryMcc, Long> {

    /*
     * Полный справочник MCC для прогрева кэша: ~4 тысячи строк, которые
     * меняются только миграцией. EntityGraph поднимает банк и категорию,
     * чтобы после транзакции не было LazyInitializationException.
     *
     * Обрати внимание: без EntityGraph обращение к bankCategory после закрытия
     * транзакции упало бы, потому что это LAZY-связь.
     */
    @EntityGraph(attributePaths = {"bankCategory", "bankCategory.category", "bankCategory.bank"})
    @Query("SELECT m FROM BankCategoryMcc m")
    List<BankCategoryMcc> findAllWithRefs();
}
