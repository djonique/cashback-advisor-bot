package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.domain.Bank;
import com.djonique.cashbackadvbot.dto.BankCategoryDto;
import com.djonique.cashbackadvbot.dto.BankDto;
import com.djonique.cashbackadvbot.repository.BankCategoryRepository;
import com.djonique.cashbackadvbot.repository.BankRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/*
 * Справочники банков и категорий меняются только миграциями Flyway,
 * поэтому кэшируем их в памяти до перезапуска приложения.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BankCatalogService {

    private final BankRepository bankRepository;
    private final BankCategoryRepository bankCategoryRepository;
    /*
     * Заполняется один раз при старте и дальше только читается,
     * поэтому I/O внутри computeIfAbsent больше нет.
     */
    private volatile Map<Long, List<BankCategoryDto>> bankCategoriesCache = Map.of();
    private volatile List<BankDto> banksCache = List.of();

    /*
     * Прогрев при старте: банки и все связи банк-категория загружаются
     * один раз, вместо запроса к БД на каждый вызов. Коллекции неизменяемые,
     * поэтому конкурентные читатели не требуют синхронизации.
     */
    @PostConstruct
    public void warmUpCache() {
        banksCache = bankRepository.findAllByOrderByDisplayOrderAsc().stream()
                .map(this::toBankDto)
                .toList();

        Map<Long, List<BankCategoryDto>> grouped = bankCategoryRepository.findAllWithRefs().stream()
                .collect(Collectors.groupingBy(
                        bankCategory -> bankCategory.getBank().getId(),
                        Collectors.mapping(
                                bankCategory -> new BankCategoryDto(
                                        bankCategory.getCategory().getId(),
                                        bankCategory.getCategory().getSlug(),
                                        bankCategory.getDisplayName()),
                                Collectors.toList())));
        bankCategoriesCache = Map.copyOf(grouped);
        log.info("Кэш справочников прогрет: банков={}, связей={}",
                banksCache.size(),
                grouped.values().stream().mapToInt(List::size).sum());
    }

    /*
     * Банки в порядке отображения для главного меню.
     *
     * Отдаём уже готовый неизменяемый список: сортировка сделана один раз при
     * прогреве по display_order, поэтому меню не зависит от порядка строк
     * в таблице и не сортирует список на каждый вызов.
     */
    public List<BankDto> getBanksOrdered() {
        return banksCache;
    }

    /*
     * Проверяет, что банк существует в справочнике.
     *
     * Нужно перед стартом мастера: bankId приходит из callback-данных,
     * которые могли устареть, если банк убрали миграцией. Без проверки мастер
     * дошёл бы до сохранения и упал на внешнем ключе.
     *
     * Параметр bankId: id из callback; null считается отсутствующим
     */
    public boolean isBankMissing(Long bankId) {
        return bankId == null
                || banksCache.stream().noneMatch(bank -> bankId.equals(bank.id()));
    }

    /*
     * Категории, которые предлагает конкретный банк.
     *
     * Читается из кэша, поэтому вызывать можно на каждое нажатие кнопки.
     * Пустой список — нормальный ответ для неизвестного банка: хендлер покажет
     * пустое меню, а не упадёт.
     *
     * Параметр bankId: id банка; null даёт пустой список
     */
    public List<BankCategoryDto> getBankCategories(Long bankId) {
        if (bankId == null) {
            return List.of();
        }
        return bankCategoriesCache.getOrDefault(bankId, List.of());
    }

    /*
     * Проверка по кэшу: пара банк↔категория не меняется без рестарта,
     * поэтому отдельный запрос в bank_category на каждое переключение
     * категории в мастере не нужен.
     */
    public boolean categoryBelongsToBank(Long bankId, Long categoryId) {
        return bankId != null && categoryId != null
                && getBankCategories(bankId).stream()
                        .anyMatch(bankCategory -> categoryId.equals(bankCategory.id()));
    }

    /*
     * Множество id категорий банка — для быстрой проверки при сохранении.
     *
     * Возвращает именно id категорий (а не связей), потому что в
     * user_bank_selection хранится category_id. Неизменяемое
     * множество защищает кэш от случайной модификации вызывающим кодом.
     */
    public Set<Long> categoryIdsOfBank(Long bankId) {
        return getBankCategories(bankId).stream()
                .map(BankCategoryDto::id)
                .collect(Collectors.toUnmodifiableSet());
    }

    /*
     * Локальное название категории у конкретного банка.
     * getDisplayName() возвращает local_name, а при его отсутствии — глобальное имя категории.
     */
    public Optional<String> findLocalCategoryName(Long bankId, Long categoryId) {
        if (bankId == null || categoryId == null) {
            return Optional.empty();
        }
        return getBankCategories(bankId).stream()
                .filter(bankCategory -> categoryId.equals(bankCategory.id()))
                .map(BankCategoryDto::displayName)
                .findFirst();
    }

    /*
     * Сужает сущность до данных кнопки.
     *
     * Заодно это точка, где кэш перестаёт зависеть от JPA: дальше в памяти лежат
     * только значения, и никакие ленивые связи не могут «выстрелить» вне транзакции.
     */
    private BankDto toBankDto(Bank bank) {
        return new BankDto(bank.getId(), bank.getName());
    }
}
