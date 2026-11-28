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

@Repository
public interface UserStateRepository extends JpaRepository<UserState, Long> {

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

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM UserState s WHERE s.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM UserState s WHERE s.user.id IN :userIds")
    void deleteByUserIds(@Param("userIds") Collection<Long> userIds);
}
