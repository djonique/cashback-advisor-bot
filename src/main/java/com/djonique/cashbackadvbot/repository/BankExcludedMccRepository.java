package com.djonique.cashbackadvbot.repository;

import com.djonique.cashbackadvbot.domain.BankExcludedMcc;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

/*
 * Доступ к исключениям MCC по банкам.
 *
 * Как и остальные справочники, читается целиком один раз при старте: набор
 * исключений меняется только миграцией, а в памяти проверка занимает O(1).
 */
@Repository
public interface BankExcludedMccRepository extends JpaRepository<BankExcludedMcc, Long> {

    /*
     * Все исключения MCC для прогрева кэша. Банк нужен только идентификатором,
     * но EntityGraph избавляет от ленивой загрузки после закрытия транзакции.
     */
    @EntityGraph(attributePaths = {"bank"})
    @Query("SELECT e FROM BankExcludedMcc e")
    List<BankExcludedMcc> findAllWithBank();
}
