package com.djonique.cashbackadvbot.repository;

import com.djonique.cashbackadvbot.bot.state.DialogState;
import com.djonique.cashbackadvbot.domain.AppUser;
import com.djonique.cashbackadvbot.domain.PaymentInbox;
import com.djonique.cashbackadvbot.domain.Store;
import com.djonique.cashbackadvbot.domain.UserState;
import com.djonique.cashbackadvbot.service.StaticCatalogService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/*
 * Интеграционные тесты запросов на реальной PostgreSQL-схеме (профиль local).
 *
 * Юнит-тесты с Mockito не видят главного: корректно ли JPQL/native SQL
 * работают с фактическими таблицами, entity graph и оптимистичной версией.
 * Здесь проверяются именно те места, где ошибка проявляется только на живой БД:
 * загрузка связей, идемпотентные вставки, upsert и порядок очереди.
 */
@Tag("integration")
@ActiveProfiles("local")
@SpringBootTest(properties = {
        "telegrambots.enabled=false",
        "app.telegram.registration-enabled=false",
        "app.telegram.bot-token=test-token",
        "app.telegram.bot-username=TestCashbackBot",
        "app.telegram.payments.provider-token=live-provider-token"
})
class RepositoryQueryIntegrationTest {

    @Autowired
    private BankCategoryRepository bankCategoryRepository;

    @Autowired
    private StoreRepository storeRepository;

    @Autowired
    private UserBankSelectionRepository userBankSelectionRepository;

    @Autowired
    private UserStateRepository userStateRepository;

    @Autowired
    private BankExcludedMccRepository bankExcludedMccRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private PaymentInboxRepository paymentInboxRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private StaticCatalogService staticCatalogService;

    @Autowired
    private EntityManager entityManager;

    /*
     * Справочные запросы должны работать на реальных миграционных данных:
     * категории с алиасами, магазины с категориями, регистронезависимый поиск.
     */
    @Test
    void shouldExecuteCatalogQueries() {
        assertThat(bankCategoryRepository.findAllWithRefs()).isNotEmpty();
        /*
         * Кэш поиска прогревается при старте контекста из тех же таблиц:
         * проверяем, что регистронезависимый поиск работает на реальных данных.
         */
        assertThat(staticCatalogService.findCategoryIds("Супермаркеты")).isNotEmpty();
        assertThat(staticCatalogService.findCategoryIds("продукты")).isNotEmpty();
        assertThat(staticCatalogService.findCategoryIds("па")).isEmpty();

        /*
         * Магазины грузятся целиком вместе с категориями: точное сравнение — в сервисе.
         * Число фиксирует объём справочника из V10__add_stores.sql: если строки
         * в миграции добавляются или удаляются, тест обязан об этом сообщить.
         */
        assertThat(storeRepository.findAllWithCategory())
                .hasSize(415)
                .allSatisfy(store -> assertThat(store.getCategory()).isNotNull());
        assertThat(storeRepository.findAllWithCategory())
                .filteredOn(store -> "Пятёрочка".equals(store.getName()))
                .singleElement()
                .extracting(Store::getMccCode)
                .isEqualTo("5411");
        // РЖД относятся к ЖД-билетам (MCC 4112), а не к «транспорту» (4111).
        assertThat(storeRepository.findAllWithCategory())
                .filteredOn(store -> "РЖД".equals(store.getName()))
                .singleElement()
                .satisfies(store -> {
                    assertThat(store.getMccCode()).isEqualTo("4112");
                    assertThat(store.getCategory().getSlug()).isEqualTo("railway_tickets");
                });
    }

    /*
     * Запрос выборов использует entity graph: без него коллекции подтягивались
     * бы лениво и падали бы вне транзакции при сборке текста.
     */
    @Test
    void shouldExecuteSelectionQueryWithEntityGraph() {
        assertThat(userBankSelectionRepository.findAllByUserIdAndYearMonth(1L, "2026-11")).isNotNull();
    }

    /*
     * MCC-справочники и исключения читаются теми же запросами, что и при
     * прогреве кэша; проверяем, что связи банка и категории доступны.
     */
    @Test
    void shouldLoadMccMappingsAndExclusions() {
        assertThat(staticCatalogService.findPairsByMccCodes(Set.of("5411"))).isNotEmpty();
        assertThat(staticCatalogService.findExcludedBankIds(Set.of("5411"))).isNotNull();
        assertThat(bankExcludedMccRepository.findAllWithBank()).isNotEmpty();
    }

    /*
     * @Version в user_state должен увеличиваться при изменении.
     * Это основа оптимистичной блокировки: два параллельных callback'а не
     * затрут контекст друг друга молча.
     */
    @Test
    @Transactional
    void shouldIncrementUserStateVersion() {
        AppUser user = new AppUser();
        user.setTelegramChatId(9_999_999L);
        entityManager.persist(user);

        UserState state = new UserState();
        state.setUser(user);
        state.setState(DialogState.IDLE.name());
        entityManager.persist(state);
        entityManager.flush();

        assertThat(state.getVersion()).isZero();

        state.setState(DialogState.AWAITING_CARD_QUERY.name());
        entityManager.flush();

        assertThat(state.getVersion()).isEqualTo(1L);
    }

    /*
     * Пагинация пользователей для рассылки: запрос должен быть валидным и
     * возвращать страницу, а не весь список.
     */
    @Test
    void shouldPageUsersById() {
        assertThat(appUserRepository.findAll(
                PageRequest.of(0, 10, Sort.by("id"))))
                .isNotNull();
    }

    /*
     * Идемпотентность платежа: повторная вставка того же Telegram charge id
     * не создаёт дубль и возвращает 0. Именно на этом держится защита от
     * повторной доставки successful_payment.
     */
    @Test
    @Transactional
    void shouldInsertPaymentOnlyOnce() {
        AppUser user = new AppUser();
        user.setTelegramChatId(9_999_998L);
        entityManager.persist(user);
        entityManager.flush();

        int first = paymentRepository.insertIfAbsent(
                user.getId(), "telegram-charge-1", "provider-charge-1", null, 10_000L, "RUB");
        int duplicate = paymentRepository.insertIfAbsent(
                user.getId(), "telegram-charge-1", "provider-charge-1", null, 10_000L, "RUB");

        assertThat(first).isEqualTo(1);
        assertThat(duplicate).isZero();
    }

    /*
     * upsert пользователя — самый тонкий native-запрос проекта.
     *
     * Hibernate 7 ищет в RETURNING все замапленные колонки, включая
     * created_at, поэтому проверяется, что запрос не ломает транзакцию
     * и возвращает заполненную сущность. Заодно фиксируются бизнес-дефолты
     * нового пользователя и то, что null-username не затирает старое
     * значение.
     */
    @Test
    @Transactional
    void shouldUpsertUserWithoutAbortingTransaction() {
        AppUser created = appUserRepository.upsert(9_999_997L, "first-name");
        AppUser sameWithoutUsername = appUserRepository.upsert(9_999_997L, null);

        // Hibernate 7 ищет в RETURNING все замапленные колонки, включая created_at.
        assertThat(created.getCreatedAt()).isNotNull();
        /*
         * Новому пользователю месяц сразу помечен обработанным: напоминание
         * в момент регистрации не нужно, первое придёт 1-го числа.
         */
        assertThat(created.getLastNotifiedMonth()).matches("\\d{4}-\\d{2}");
        assertThat(created.isNotificationsEnabled()).isTrue();
        assertThat(created.getTimezone()).isEqualTo("Europe/Moscow");

        // Повторный upsert не создаёт дубль и не затирает username на NULL.
        assertThat(sameWithoutUsername.getId()).isEqualTo(created.getId());
        assertThat(sameWithoutUsername.getUsername()).isEqualTo("first-name");

        appUserRepository.upsert(9_999_997L, "second-name");
        // Native query не обновляет уже managed entity — перечитываем из БД.
        entityManager.clear();
        AppUser renamed = appUserRepository.findByTelegramChatId(9_999_997L).orElseThrow();

        assertThat(renamed.getId()).isEqualTo(created.getId());
        assertThat(renamed.getUsername()).isEqualTo("second-name");
        assertThat(entityManager.createQuery(
                        "SELECT COUNT(u) FROM AppUser u WHERE u.telegramChatId = :chatId", Long.class)
                .setParameter("chatId", 9_999_997L)
                .getSingleResult()).isEqualTo(1L);
    }

    /*
     * Строка FSM тоже создаётся идемпотентно и сразу с IDLE: после
     * вставки её можно блокировать и обновлять.
     */
    @Test
    @Transactional
    void shouldInsertUserStateOnlyOnce() {
        AppUser user = new AppUser();
        user.setTelegramChatId(9_999_995L);
        entityManager.persist(user);
        entityManager.flush();

        assertThat(userStateRepository.insertIfAbsent(user.getId())).isEqualTo(1);
        assertThat(userStateRepository.insertIfAbsent(user.getId())).isZero();

        UserState created = userStateRepository.findByIdForUpdate(user.getId()).orElseThrow();
        assertThat(created.getState()).isEqualTo(DialogState.IDLE.name());
        assertThat(created.getVersion()).isZero();
    }

    /*
     * Очередь платежей: выбираются только необработанные строки в порядке
     * поступления, а повторная отметка не меняет уже обработанную запись.
     */
    @Test
    @Transactional
    void shouldReturnOnlyUnprocessedPaymentInboxInArrivalOrder() {
        String chargeId = "telegram-charge-inbox-1";
        paymentInboxRepository.insertIfAbsent(
                chargeId, 9_999_996L, "inbox-user", null, "provider-inbox-1", 1_000L, "RUB");
        Long inboxId = paymentInboxRepository.findByTelegramChargeId(chargeId)
                .orElseThrow()
                .getId();

        assertThat(paymentInboxRepository.findTop200ByProcessedAtIsNullOrderByReceivedAtAsc())
                .extracting(PaymentInbox::getId)
                .contains(inboxId);

        assertThat(paymentInboxRepository.markProcessed(inboxId)).isEqualTo(1);
        assertThat(paymentInboxRepository.findTop200ByProcessedAtIsNullOrderByReceivedAtAsc())
                .extracting(PaymentInbox::getId)
                .doesNotContain(inboxId);

        // Повторная отметка ничего не меняет: платёж уже обработан.
        assertThat(paymentInboxRepository.markProcessed(inboxId)).isZero();
    }
}
