package com.djonique.cashbackadvbot.repository;

import com.djonique.cashbackadvbot.domain.Category;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

/*
 * Доступ к справочнику категорий.
 *
 * В БД за категориями ходим только на старте: дальше StaticCatalogService
 * отвечает на «какую категорию имел в виду пользователь» по памяти.
 */
@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {

    /*
     * Категории вместе с алиасами для прогрева кэша поиска по названию.
     * Справочник меняется только миграцией, поэтому в БД за ним ходим
     * один раз при старте.
     *
     * DISTINCT обязателен: EntityGraph делает JOIN с category_alias, и без него
     * одна категория с тремя алиасами вернулась бы тремя строками.
     */
    @EntityGraph(attributePaths = {"aliases"})
    @Query("SELECT DISTINCT c FROM Category c")
    List<Category> findAllWithAliases();
}
