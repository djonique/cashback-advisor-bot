package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.domain.BankCategoryMcc;
import com.djonique.cashbackadvbot.domain.BankExcludedMcc;
import com.djonique.cashbackadvbot.domain.Category;
import com.djonique.cashbackadvbot.domain.CategoryAlias;
import com.djonique.cashbackadvbot.dto.BankCategoryKey;
import com.djonique.cashbackadvbot.repository.BankCategoryMccRepository;
import com.djonique.cashbackadvbot.repository.BankExcludedMccRepository;
import com.djonique.cashbackadvbot.repository.CategoryRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/*
 * Статические справочники поиска: категории с алиасами, MCC-коды и
 * исключения банков. Всё это меняется только миграцией Flyway, поэтому
 * загружается один раз при старте. Раньше на каждый поиск уходило до трёх
 * запросов к БД, теперь — ноль.
 *
 * Объём: 45 категорий, 107 алиасов, 3972 связи MCC, 383 исключения.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StaticCatalogService {

    private final CategoryRepository categoryRepository;
    private final BankCategoryMccRepository bankCategoryMccRepository;
    private final BankExcludedMccRepository bankExcludedMccRepository;

    private volatile Map<String, Set<Long>> categoryIdsByNameOrAlias = Map.of();
    private volatile Map<String, Set<BankCategoryKey>> pairsByMcc = Map.of();
    private volatile Map<String, Set<Long>> excludedBankIdsByMcc = Map.of();

    @PostConstruct
    public void warmUpCache() {
        categoryIdsByNameOrAlias = loadCategoryIds();
        pairsByMcc = loadMccPairs();
        excludedBankIdsByMcc = loadExcludedBanks();
        log.info("Кэш поиска прогрет: названий={}, MCC={}, исключений={}",
                categoryIdsByNameOrAlias.size(), pairsByMcc.size(), excludedBankIdsByMcc.size());
    }

    /*
     * ID категорий по точному названию или алиасу без учёта регистра.
     * Пустой результат означает «такой категории нет», и это отличается
     * от «пользователь ввёл мусор» только на уровне вызывающего кода.
     */
    public Set<Long> findCategoryIds(String text) {
        if (text == null) {
            return Set.of();
        }
        return categoryIdsByNameOrAlias.getOrDefault(normalize(text), Set.of());
    }

    public Set<BankCategoryKey> findPairsByMccCodes(Collection<String> mccCodes) {
        if (mccCodes == null || mccCodes.isEmpty()) {
            return Set.of();
        }
        Set<BankCategoryKey> pairs = new HashSet<>();
        for (String mccCode : mccCodes) {
            pairs.addAll(pairsByMcc.getOrDefault(mccCode, Set.of()));
        }
        return pairs;
    }

    public Set<Long> findExcludedBankIds(Collection<String> mccCodes) {
        if (mccCodes == null || mccCodes.isEmpty()) {
            return Set.of();
        }
        Set<Long> bankIds = new HashSet<>();
        for (String mccCode : mccCodes) {
            bankIds.addAll(excludedBankIdsByMcc.getOrDefault(mccCode, Set.of()));
        }
        return bankIds;
    }

    private Map<String, Set<Long>> loadCategoryIds() {
        Map<String, Set<Long>> result = new HashMap<>();
        for (Category category : categoryRepository.findAllWithAliases()) {
            addCategoryName(result, category.getName(), category.getId());
            if (category.getAliases() != null) {
                for (CategoryAlias alias : category.getAliases()) {
                    addCategoryName(result, alias.getAlias(), category.getId());
                }
            }
        }
        return toImmutable(result);
    }

    private Map<String, Set<BankCategoryKey>> loadMccPairs() {
        Map<String, Set<BankCategoryKey>> result = new HashMap<>();
        for (BankCategoryMcc mcc : bankCategoryMccRepository.findAllWithRefs()) {
            if (mcc.getMccCode() == null) {
                continue;
            }
            result.computeIfAbsent(normalize(mcc.getMccCode()), key -> new HashSet<>())
                    .add(new BankCategoryKey(
                            mcc.getBankCategory().getBank().getId(),
                            mcc.getBankCategory().getCategory().getId()));
        }
        return toImmutable(result);
    }

    private Map<String, Set<Long>> loadExcludedBanks() {
        Map<String, Set<Long>> result = new HashMap<>();
        for (BankExcludedMcc excluded : bankExcludedMccRepository.findAllWithBank()) {
            if (excluded.getMccCode() == null) {
                continue;
            }
            result.computeIfAbsent(normalize(excluded.getMccCode()), key -> new HashSet<>())
                    .add(excluded.getBank().getId());
        }
        return toImmutable(result);
    }

    private static void addCategoryName(Map<String, Set<Long>> target, String name, Long categoryId) {
        if (name == null || name.isBlank()) {
            return;
        }
        target.computeIfAbsent(normalize(name), key -> new HashSet<>()).add(categoryId);
    }

    private static <T> Map<String, Set<T>> toImmutable(Map<String, Set<T>> source) {
        Map<String, Set<T>> result = new HashMap<>(source.size());
        source.forEach((key, value) -> result.put(key, Set.copyOf(value)));
        return Map.copyOf(result);
    }

    private static String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }
}
