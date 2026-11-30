package com.djonique.cashbackadvbot.repository;

import com.djonique.cashbackadvbot.domain.UserBankSelection;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/*
 * Выборы категорий пользователей по месяцам.
 *
 * Ключевая идея: месяц — часть условия каждого запроса, а не отдельная таблица.
 * Поэтому смена месяца не требует миграции данных и не блокирует пользователя.
 */
@Repository
public interface UserBankSelectionRepository extends JpaRepository<UserBankSelection, Long> {

    /*
     * Активные выборы пользователя за конкретный месяц.
     *
     * Именно этот запрос реализует «ленивый сброс»: старые строки остаются в БД,
     * но в интерфейс не попадают, потому что yearMonth — текущий месяц
     * в зоне пользователя.
     *
     * @EntityGraph поднимает банк и категорию сразу: дальше сервис работает
     * вне транзакции и не должен наткнуться на ленивые прокси.
     *
     * Параметр userId: id пользователя
     * Параметр yearMonth: месяц в формате YYYY-MM
     */
    @EntityGraph(attributePaths = {"bank", "category"})
    List<UserBankSelection> findAllByUserIdAndYearMonth(Long userId, String yearMonth);

    /*
     * Удаляет выборы пользователя по конкретному банку за месяц.
     *
     * Вызывается перед повторной вставкой: мастер сохраняет настройки как
     * «заменить всё для этого банка», поэтому старые записи нужно убрать, иначе
     * при повторном прохождении мастера остались бы категории, которые
     * пользователь снял.
     *
     * @Modifying(clearAutomatically = true) очищает persistence context:
     * без этого Hibernate мог бы вернуть из первого уровня кэша уже удалённые сущности.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            DELETE FROM UserBankSelection s
            WHERE s.user.id = :userId
              AND s.bank.id = :bankId
              AND s.yearMonth = :yearMonth
            """)
    void deleteSelection(@Param("userId") Long userId,
                         @Param("bankId") Long bankId,
                         @Param("yearMonth") String yearMonth);

    /*
     * Фоновая очистка: удаляет выборы старше указанного месяца.
     *
     * Зачем: ленивый сброс скрывает старые данные, но не удаляет их, и таблица
     * росла бы бесконечно. Порог считается с запасом в месяц (см.
     * MonthlyNotificationService), поэтому свежие записи не задеваются
     * даже при разбросе часовых зон.
     *
     * Параметр currentMonth: граница в формате YYYY-MM; всё, что строго меньше, удаляется
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM UserBankSelection u WHERE u.yearMonth < :currentMonth")
    void deleteOldSelections(@Param("currentMonth") String currentMonth);
}
