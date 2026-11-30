package com.djonique.cashbackadvbot.repository;

import com.djonique.cashbackadvbot.domain.AppUser;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/*
 * Пользователи бота.
 *
 * Здесь сосредоточена вся «неприятная» конкурентность: upsert по chatId и точечные
 * UPDATE для рассылки. Обычный save() для этих задач не подходит —
 * он делает SELECT + INSERT/UPDATE и проигрывает гонку повторной доставке.
 */
@Repository
public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    /*
     * Ищет пользователя по чату Telegram.
     *
     * Spring Data генерирует WHERE telegram_chat_id = ?; колонка уникальна,
     * поэтому результат — Optional. В обычном пути регистрации этот метод
     * не используется: там атомарный #upsert, а этот нужен для чтения
     * уже известного пользователя.
     */
    Optional<AppUser> findByTelegramChatId(Long telegramChatId);

    /*
     * Keyset-выборка для рассылки: id строго больше последнего обработанного.
     * Так падение и перезапуск не сдвигают страницы и не пропускают людей.
     *
     * Фильтры:
     * - zone — у каждого пользователя своя полночь, поэтому рассылка идёт по зонам;
     * - notificationsEnabled — пользователь сам отключил напоминания;
     * - telegramBlockedAt — Telegram вернул 403, слать бессмысленно;
     * - lastNotifiedMonth < :month — уже уведомлён за этот месяц в своей зоне.
     *   Именно «меньше», а не «не равно»: при смене зоны назад через границу
     *   месяца (Владивосток уже в декабре, Калининград ещё в ноябре) нельзя
     *   присылать напоминание за прошлый месяц повторно.
     */
    @Query("""
            SELECT u FROM AppUser u
            WHERE u.id > :lastId
              AND u.timezone = :zone
              AND u.notificationsEnabled = true
              AND u.telegramBlockedAt IS NULL
              AND (u.lastNotifiedMonth IS NULL OR u.lastNotifiedMonth < :month)
            ORDER BY u.id
            """)
    List<AppUser> findUsersToNotify(@Param("zone") String zone,
                                    @Param("month") String month,
                                    @Param("lastId") Long lastId,
                                    Pageable pageable);

    /*
     * Зоны, в которых есть кому отправлять напоминание. Фильтры совпадают
     * с частичным индексом idx_app_user_notify, поэтому планировщик не
     * обходит зоны, где все пользователи отписались или заблокировали бота.
     */
    @Query("""
            SELECT DISTINCT u.timezone FROM AppUser u
            WHERE u.notificationsEnabled = true
              AND u.telegramBlockedAt IS NULL
            """)
    List<String> findNotifiableTimezones();

    /*
     * Атомарный upsert: одна вставка вместо «select + insert + ловля
     * DataIntegrityViolationException». Внутри уже открытой транзакции
     * (например, при обработке платежа) constraint violation пометил бы
     * транзакцию rollback-only, поэтому гонку двух доставок update нужно
     * разводить на уровне SQL.
     *
     * username не перетирается на NULL: если Telegram не прислал имя,
     * остаётся последнее известное значение.
     *
     * Новому пользователю сразу ставим last_notified_month: он только что
     * прошёл /start и увидел инструкцию, а напоминание через 5 минут
     * выглядело бы как потеря настроек. Первое напоминание придёт 1-го числа.
     * На момент вставки зона — дефолтная Europe/Moscow (колонка timezone
     * имеет DEFAULT), поэтому месяц считается по Москве.
     *
     * RETURNING перечисляет ВСЕ колонки, замапленные в AppUser: Hibernate 7
     * при возврате сущности из native query ищет их в ResultSet по имени.
     */
    @Query(value = """
            INSERT INTO app_user(telegram_chat_id, username, last_notified_month)
            VALUES (:chatId, :username,
                    to_char(now() AT TIME ZONE 'Europe/Moscow', 'YYYY-MM'))
            ON CONFLICT (telegram_chat_id) DO UPDATE
               SET username = COALESCE(EXCLUDED.username, app_user.username),
                   telegram_blocked_at = NULL
            RETURNING id, telegram_chat_id, username, timezone, created_at,
                      last_notified_month, notifications_enabled, telegram_blocked_at
            """, nativeQuery = true)
    AppUser upsert(@Param("chatId") Long chatId, @Param("username") String username);

    /*
     * Точечные отметки рассылки: вместо save(detached user) с SELECT + UPDATE
     * на каждого получателя уходит один UPDATE. При 100k пользователей это
     * вдвое меньше запросов и никакой лишней загрузки сущностей.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Transactional
    @Query("UPDATE AppUser u SET u.lastNotifiedMonth = :month WHERE u.id = :id")
    int markNotified(@Param("id") Long id, @Param("month") String month);

    /*
     * Помечает пользователя как заблокировавшего бота.
     *
     * Вызывается при 403 от Telegram. Отметка не удаляет выборы и не выключает
     * напоминания навсегда: следующий upsert при обращении пользователя
     * сбросит её в NULL, и рассылка снова начнёт его видеть.
     *
     * Параметр blockedAt: момент, когда Telegram вернул 403 (из Clock, не Instant.now())
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Transactional
    @Query("UPDATE AppUser u SET u.telegramBlockedAt = :blockedAt WHERE u.id = :id")
    int markBlocked(@Param("id") Long id, @Param("blockedAt") Instant blockedAt);
}
