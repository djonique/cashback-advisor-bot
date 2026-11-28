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

    public List<BankDto> getBanksOrdered() {
        return banksCache;
    }

    public boolean isBankMissing(Long bankId) {
        return bankId == null
                || banksCache.stream().noneMatch(bank -> bankId.equals(bank.id()));
    }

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

    private BankDto toBankDto(Bank bank) {
        return new BankDto(bank.getId(), bank.getName());
    }
}
