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
 * Объём по текущим миграциям: 68 категорий, 242 алиаса,
 * 4447 связей MCC, 567 исключений.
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

    /*
     * Строит все три индекса поиска при старте.
     *
     * Три независимых Map — это три ответа на три вопроса:
     *
     * - «какие категории называются так-то?» — поиск по тексту;
     * - «какие пары банк↔категория соответствуют MCC?» — поиск по коду;
     * - «какие банки исключили этот MCC?» — фильтр «Все покупки».
     *
     * После прогрева поиск не делает запросов в БД вообще.
     */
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

    /*
     * Пары «банк + категория», которые покрывают данные MCC-коды.
     *
     * На вход приходит несколько кодов, потому что у магазина их может быть
     * несколько (например, разные точки одной сети). Объединение множеств даёт
     * все допустимые пары; дальше CashbackAdvisorService отфильтрует их
     * по выборам пользователя и исключениям банка.
     *
     * Параметр mccCodes: коды из ввода или магазина; null/пусто — пустой результат
     */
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

    /*
     * Банки, которые исключили хотя бы один из этих MCC.
     *
     * Зачем: категория «Все покупки» формально подходит к любому коду, но банк
     * может вывести из кешбэка наличные, переводы, лотереи и т.п. Такие банки
     * нужно убрать из рекомендации, даже если процент у них больше.
     *
     * Параметр mccCodes: проверяемые коды
     * Возвращает: id банков, для которых код исключён
     */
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

    /*
     * Строит индекс «название или алиас → id категорий».
     *
     * Одна категория попадает в индекс под своим именем и под каждым алиасом.
     * Значение — множество, потому что разные категории могут делить один алиас
     * («кафе» вполне может относиться к двум похожим категориям).
     */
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

    /*
     * Строит индекс «MCC → пары банк↔категория».
     *
     * Строки без кода пропускаем: такая запись бесполезна для поиска и только
     * занимала бы место в памяти. Ключ нормализуем, чтобы «5411» и «5411 » не
     * оказались разными кодами.
     */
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

    /*
     * Строит индекс «MCC → банки, которые его исключили».
     *
     * Храним именно id банков, а не сущности: в памяти нужен только признак
     * «этот банк сюда не пускаем», а вся остальная информация о банке уже есть
     * в кэше BankCatalogService.
     */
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

    /*
     * Добавляет одно имя (название или алиас) в индекс категорий.
     *
     * Пустые строки пропускаем: "" в индексе означал бы, что пустой ввод
     * пользователя находит какую-то категорию. computeIfAbsent создаёт
     * множество только при первом имени, экономя память.
     */
    private static void addCategoryName(Map<String, Set<Long>> target, String name, Long categoryId) {
        if (name == null || name.isBlank()) {
            return;
        }
        target.computeIfAbsent(normalize(name), key -> new HashSet<>()).add(categoryId);
    }

    /*
     * Замораживает индекс перед публикацией в поле кэша.
     *
     * Двойная работа (Set.copyOf + Map.copyOf) нужна, потому что
     * неизменяемость должна быть на обоих уровнях: иначе кто-то мог бы изменить
     * множество внутри «неизменяемой» карты, и кэш поехал бы у всех пользователей.
     */
    private static <T> Map<String, Set<T>> toImmutable(Map<String, Set<T>> source) {
        Map<String, Set<T>> result = new HashMap<>(source.size());
        source.forEach((key, value) -> result.put(key, Set.copyOf(value)));
        return Map.copyOf(result);
    }

    /*
     * Единая нормализация ключей поиска.
     *
     * Locale.ROOT фиксирует правила регистра независимо от локали сервера.
     * Один и тот же метод применяется и при построении индекса, и при поиске —
     * это гарантия, что «Пятёрочка» и «пятёрочка» попадут в один ключ.
     */
    private static String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }
}
