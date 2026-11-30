package com.djonique.cashbackadvbot.repository;

import com.djonique.cashbackadvbot.domain.BankCategory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

/*
 * Доступ к связям «банк умеет категорию».
 *
 * Используется при прогреве кэша: после старта все проверки «эта категория есть
 * у этого банка?» идут по памяти, без запросов в БД.
 */
@Repository
public interface BankCategoryRepository extends JpaRepository<BankCategory, Long> {

    /*
     * Все связи банк-категория для прогрева in-memory кэша при старте.
     * EntityGraph подгружает bank и category одним запросом, чтобы после
     * возврата из репозитория не было LazyInitializationException.
     *
     * Зачем сортировка по имени категории: она задаёт стабильный порядок кнопок
     * мастера, не зависящий от физического порядка строк в таблице.
     */
    @EntityGraph(attributePaths = {"bank", "category"})
    @Query("""
            SELECT bc FROM BankCategory bc
            ORDER BY bc.category.name
            """)
    List<BankCategory> findAllWithRefs();
}
