package com.djonique.cashbackadvbot.repository;

import com.djonique.cashbackadvbot.domain.BankCategoryMcc;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BankCategoryMccRepository extends JpaRepository<BankCategoryMcc, Long> {

    /*
     * Полный справочник MCC для прогрева кэша: ~4 тысячи строк, которые
     * меняются только миграцией. EntityGraph поднимает банк и категорию,
     * чтобы после транзакции не было LazyInitializationException.
     */
    @EntityGraph(attributePaths = {"bankCategory", "bankCategory.category", "bankCategory.bank"})
    @Query("SELECT m FROM BankCategoryMcc m")
    List<BankCategoryMcc> findAllWithRefs();
}
