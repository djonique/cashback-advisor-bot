package com.djonique.cashbackadvbot.repository;

import com.djonique.cashbackadvbot.domain.BankCategory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BankCategoryRepository extends JpaRepository<BankCategory, Long> {

    /*
     * Все связи банк-категория для прогрева in-memory кэша при старте.
     * EntityGraph подгружает bank и category одним запросом, чтобы после
     * возврата из репозитория не было LazyInitializationException.
     */
    @EntityGraph(attributePaths = {"bank", "category"})
    @Query("""
            SELECT bc FROM BankCategory bc
            ORDER BY bc.category.name
            """)
    List<BankCategory> findAllWithRefs();
}
