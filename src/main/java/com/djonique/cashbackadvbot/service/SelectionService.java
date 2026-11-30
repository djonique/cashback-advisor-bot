package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.domain.*;
import com.djonique.cashbackadvbot.dto.ActiveSelectionDto;
import com.djonique.cashbackadvbot.dto.SelectionInput;
import com.djonique.cashbackadvbot.exception.ValidationException;
import com.djonique.cashbackadvbot.repository.UserBankSelectionRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/*
 * Выборы категорий кешбэка пользователя за текущий месяц.
 *
 * Два правила, которые задают всё остальное:
 *
 * - месяц всегда берётся из TimeZoneService для конкретного пользователя,
 *       а не из системных часов;
 * - настройки одного банка сохраняются как «заменить целиком»: удалить старые
 *       строки и вставить новые в одной транзакции.
 *
 * Второе правило избавляет от отдельного сценария «снять категорию»: мастер просто
 * присылает итоговый набор, а сервис приводит БД к нему.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SelectionService {

    private final UserBankSelectionRepository userBankSelectionRepository;
    private final BankCatalogService bankCatalogService;
    private final EntityManager entityManager;
    private final TimeZoneService timeZoneService;

    /*
     * Активные выборы пользователя за его текущий месяц.
     *
     * Именно здесь происходит «ленивый сброс»: старые строки никто не удаляет
     * при смене месяца, но фильтр по yearMonth их не вернёт. Поэтому
     * 1-го числа пользователь видит пустой список и понимает, что пора выбрать
     * категории заново.
     *
     * Возвращаем DTO, а не сущности: конвертация читает локальные названия категорий
     * из кэша и не оставляет вызывающему коду ленивых связей JPA.
     *
     * Параметр userId: id пользователя
     * Возвращает: выборы за текущий месяц в его зоне; пустой список, если ничего не выбрано
     */
    @Transactional(readOnly = true)
    public List<ActiveSelectionDto> getActiveSelections(Long userId) {
        String yearMonth = timeZoneService.currentMonth(userId);
        return userBankSelectionRepository.findAllByUserIdAndYearMonth(userId, yearMonth).stream()
                .map(this::toDto)
                .toList();
    }

    /*
     * Заменяет настройки пользователя по одному банку за текущий месяц.
     *
     * Порядок шагов продуман:
     *
     * - валидируем проценты и принадлежность категорий банку — до любых изменений,
     *       чтобы не удалить старые настройки и не упасть на середине;
     * - удаляем прежние выборы этого банка за месяц;
     * - вставляем новые.
     *
     * Всё это одна транзакция: при ошибке на любом шаге БД откатится к прежнему
     * состоянию, и пользователь не останется с половиной настроек.
     *
     * Пустой список — легальный сценарий «снять все категории»: старые записи
     * удаляются, новые не вставляются.
     *
     * Параметр userId: id пользователя
     * Параметр bankId: банк, настройки которого заменяем
     * Параметр items: итоговый набор «категория + процент»; null трактуется как пустой
     * Бросает ValidationException: если процент вне диапазона или категория не принадлежит банку
     */
    @Transactional
    public void replaceSelection(Long userId, Long bankId, List<SelectionInput> items) {
        String yearMonth = timeZoneService.currentMonth(userId);
        List<SelectionInput> safeItems = items == null ? List.of() : items;

        safeItems.forEach(this::validatePercent);

        if (!safeItems.isEmpty()) {
            Set<Long> allowedCategoryIds = bankCatalogService.categoryIdsOfBank(bankId);
            safeItems.forEach(item -> validateCategoryBelongsToBank(item, allowedCategoryIds));
        }

        log.info("Saving selection: userId={}, bankId={}, items={}", userId, bankId, safeItems);

        userBankSelectionRepository.deleteSelection(userId, bankId, yearMonth);

        if (safeItems.isEmpty()) {
            log.info("Выборы очищены: userId={}, bankId={}, yearMonth={}", userId, bankId, yearMonth);
            return;
        }

        Bank bank = entityManager.getReference(Bank.class, bankId);
        List<UserBankSelection> selections = safeItems.stream()
                .map(item -> createSelection(userId, bank, item, yearMonth))
                .toList();
        userBankSelectionRepository.saveAll(selections);
    }

    /*
     * Превращает строку БД в плоский DTO для рекомендаций.
     *
     * Название категории берём из кэша банка: у одного банка «Супермаркеты» могут
     * называться иначе, и пользователь должен видеть привычный ему текст. Если
     * локального названия нет, откатываемся к общему.
     */
    private ActiveSelectionDto toDto(UserBankSelection selection) {
        Bank bank = selection.getBank();
        Category category = selection.getCategory();
        // Локальное название берём из кэша справочника банков, без запроса в bank_category.
        String categoryName = bankCatalogService
                .findLocalCategoryName(bank.getId(), category.getId())
                .orElse(category.getName());
        return new ActiveSelectionDto(
                bank.getId(),
                bank.getName(),
                category.getId(),
                category.getSlug(),
                categoryName,
                selection.getCashbackPercent());
    }

    /*
     * Собирает новую сущность выбора.
     *
     * entityManager.getReference вместо findById — намеренно:
     * нам нужны только внешние ключи, и Hibernate вставит id без лишнего SELECT.
     * Если бы здесь стоял findById, сохранение десяти категорий сделало бы
     * десять лишних запросов к справочникам.
     */
    private UserBankSelection createSelection(Long userId, Bank bank, SelectionInput item, String yearMonth) {
        UserBankSelection selection = new UserBankSelection();
        selection.setUser(entityManager.getReference(AppUser.class, userId));
        selection.setBank(bank);
        selection.setCategory(entityManager.getReference(Category.class, item.categoryId()));
        selection.setYearMonth(yearMonth);
        selection.setCashbackPercent(item.percent());
        return selection;
    }

    /*
     * Проверяет процент до записи в БД.
     *
     * Правило домена «0 < процент <= 100» живёт в CashbackPercent,
     * чтобы UI и сервис не разошлись в трактовке. Здесь мы лишь превращаем
     * результат проверки в понятную пользователю ошибку.
     */
    private void validatePercent(SelectionInput item) {
        if (!CashbackPercent.isValid(item.percent())) {
            throw new ValidationException("Процент должен быть больше 0 и не больше 100");
        }
    }

    /*
     * Проверяет, что банк действительно предлагает эту категорию.
     *
     * Зачем: callback-данные приходят из клиента Telegram, и подставить чужой
     * categoryId технически возможно. Без проверки в БД появилась бы пара
     * «банк + категория», которой не существует, и рекомендация советовала бы
     * несуществующий кешбэк.
     */
    private void validateCategoryBelongsToBank(SelectionInput item, Set<Long> allowedCategoryIds) {
        if (!allowedCategoryIds.contains(item.categoryId())) {
            throw new ValidationException("Категория не принадлежит выбранному банку");
        }
    }
}
