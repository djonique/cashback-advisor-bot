package com.djonique.cashbackadvbot.repository;

import com.djonique.cashbackadvbot.domain.Bank;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/*
 * Доступ к справочнику банков.
 *
 * Метод вызывается один раз при старте приложения (BankCatalogService),
 * поэтому здесь нет ни кэша, ни сложных запросов: справочник меняется только
 * миграцией Flyway.
 */
@Repository
public interface BankRepository extends JpaRepository<Bank, Long> {

    /*
     * Все банки в порядке, заданном колонкой display_order.
     *
     * Spring Data разбирает имя метода как ORDER BY display_order ASC,
     * то есть порядок кнопок в меню определяется данными, а не кодом. Так новый
     * банк можно вставить в нужное место миграцией, не трогая KeyboardFactory.
     */
    List<Bank> findAllByOrderByDisplayOrderAsc();
}
