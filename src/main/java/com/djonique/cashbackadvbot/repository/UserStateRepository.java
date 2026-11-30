package com.djonique.cashbackadvbot.repository;

import com.djonique.cashbackadvbot.domain.UserState;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;

/*
 * Хранилище FSM-состояний пользователей.
 *
 * Кроме обычного CRUD здесь есть два неочевидных приёма: пессимистическая
 * блокировка строки и «вставить, если нет». Вместе они делают обновление
 * состояния безопасным, даже если два сообщения одного чата обрабатываются
 * почти одновременно.
 */
@Repository
public interface UserStateRepository extends JpaRepository<UserState, Long> {

    /*
     * Читает состояние с блокировкой строки до конца транзакции
     * (SELECT ... FOR UPDATE).
     *
     * Зачем: @Version ловит конфликт только на коммите и бросает исключение.
     * А для диалога нужно не «упасть», а аккуратно применить изменение к свежим
     * данным. Блокировка сериализует апдейты одного пользователя, не мешая остальным.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM UserState s WHERE s.id = :id")
    Optional<UserState> findByIdForUpdate(@Param("id") Long id);

    /*
     * Гарантирует, что строка состояния существует до SELECT ... FOR UPDATE.
     * Блокировка несуществующей строки ничего не блокирует: два первых
     * апдейта одного пользователя оба ушли бы в INSERT и один упал бы
     * на PK violation. ON CONFLICT DO NOTHING делает вставку безопасной.
     *
     * state = IDLE — временное значение: в той же транзакции вызывающий
     * метод всё равно выставит актуальное состояние.
     */
    @Modifying(flushAutomatically = true)
    @Query(value = """
            INSERT INTO user_state (user_id, state, context)
            VALUES (:userId, 'IDLE', NULL)
            ON CONFLICT (user_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("userId") Long userId);

    /*
     * Удаляет состояние одного пользователя.
     *
     * Нужно, когда диалог завершён или контекст устарел: строка без состояния
     * дешевле, чем строка с мусором, и не мешает следующим сценариям.
     * clearAutomatically обязателен, иначе удалённая сущность останется
     * в persistence context текущей транзакции.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM UserState s WHERE s.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);

    /*
     * Удаляет состояния пачкой — при массовой рассылке напоминаний.
     *
     * Зачем: перед новым месяцем у сотен пользователей нужно сбросить старый
     * черновик мастера. Один DELETE ... IN вместо N отдельных удалений
     * экономит запросы и время удержания транзакции.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM UserState s WHERE s.user.id IN :userIds")
    void deleteByUserIds(@Param("userIds") Collection<Long> userIds);
}
