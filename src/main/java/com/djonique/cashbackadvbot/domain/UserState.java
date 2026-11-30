package com.djonique.cashbackadvbot.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/*
 * Состояние диалога пользователя — FSM (машина состояний) бота в таблице user_state.
 *
 * Зачем в БД, а не в Map в памяти: бот может перезапуститься, а пользователь —
 * прислать следующее сообщение уже после рестарта. Если состояние потерять, бот забудет,
 * что ждёт ввод процента, и ответит «Я вас не понял».
 *
 * Первичный ключ совпадает с app_user.id (@MapsId): у пользователя
 * не больше одного активного состояния.
 */
@Entity
@Table(name = "user_state")
@Getter
@Setter
@NoArgsConstructor
public class UserState {

    // Тот же идентификатор, что у AppUser; заполняется Hibernate через @MapsId.
    @Id
    @Column(name = "user_id")
    private Long userId;

    // Ссылка на владельца состояния; ленивая, чтобы не тянуть всю строку пользователя.
    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    // Имя состояния из DialogState (храним строкой, чтобы схема не зависела от enum).
    @Column(name = "state", nullable = false, length = 50)
    private String state;

    /*
     * Черновик диалога в JSONB: выбранный банк, категории и уже введённые проценты.
     * JSONB, а не набор колонок, потому что состав контекста у разных состояний разный
     * и меняется без миграций. Читает/пишет его UserStateService через Jackson.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "context", columnDefinition = "jsonb")
    private String context;

    /*
     * Оптимистическая блокировка: если пользователь успел нажать две кнопки подряд,
     * вторая транзакция получит OptimisticLockException вместо тихой перезаписи
     * контекста первой. Без этой колонки одно нажатие могло бы «съесть» другое.
     */
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}
