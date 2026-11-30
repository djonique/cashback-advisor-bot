package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.domain.Store;
import com.djonique.cashbackadvbot.repository.StoreRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/*
 * In-memory каталог магазинов.
 *
 * Справочник маленький (сотни строк) и меняется редко, поэтому держим его
 * в памяти: поиск по названию и алиасам становится O(1) вместо полного
 * сканирования таблицы на каждый запрос пользователя.
 *
 * Кэш неизменяемый: снимок строится при старте, а ссылка на него
 * подменяется атомарно, поэтому читатели никогда не видят «полусобранный»
 * кэш и не требуют блокировок.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StoreCatalogService {

    private static final String ALIAS_SEPARATOR = ",";

    private final StoreRepository storeRepository;

    private volatile Catalog catalog = Catalog.empty();

    /*
     * Первичная загрузка на старте. Ошибку не глотаем: если БД недоступна,
     * приложение и так не поднимется (Flyway), а работать без магазинов нельзя.
     */
    @PostConstruct
    void loadOnStartup() {
        reload();
        log.info("Каталог магазинов загружен при старте: {} записей", catalog.storeCount());
    }

    /*
     * Точное совпадение без учёта регистра — по названию или по любому алиасу.
     * Возвращает несколько магазинов, если один алиас встречается у разных сетей.
     */
    public List<Store> findByNameOrAlias(String text) {
        List<Store> stores = catalog.byKey().get(normalize(text));
        return stores == null ? List.of() : stores;
    }

    /*
     * Перечитывает весь каталог и атомарно подменяет снимок.
     *
     * Пока строится новый индекс, читатели продолжают видеть старый — поэтому
     * блокировки не нужны. Ссылка volatile, чтобы новый снимок был виден
     * всем потокам сразу после присваивания.
     */
    private void reload() {
        List<Store> stores = storeRepository.findAllWithCategory();
        catalog = new Catalog(buildIndex(stores), stores.size());
    }

    /*
     * Индекс: ключ — нормализованное название или алиас, значение — магазины
     * с таким ключом. Category у Store загружена через EntityGraph, поэтому
     * обращение к ней после закрытия сессии безопасно.
     */
    private Map<String, List<Store>> buildIndex(List<Store> stores) {
        Map<String, LinkedHashSet<Store>> index = new HashMap<>();
        for (Store store : stores) {
            addKey(index, store.getName(), store);
            if (store.getAliases() == null || store.getAliases().isBlank()) {
                continue;
            }
            // Алиасы хранятся одной строкой через запятую.
            for (String alias : store.getAliases().split(ALIAS_SEPARATOR)) {
                addKey(index, alias, store);
            }
        }

        Map<String, List<Store>> immutable = new HashMap<>(index.size());
        // LinkedHashSet убирает дубли, когда алиас совпадает с названием магазина.
        index.forEach((key, value) -> immutable.put(key, List.copyOf(value)));
        return Map.copyOf(immutable);
    }

    /*
     * Добавляет один ключ (название или алиас) в индекс.
     *
     * Пустой ключ пропускаем: иначе в индексе появилась бы запись "",
     * и пустой ввод пользователя неожиданно находил бы магазины.
     * LinkedHashSet сохраняет порядок и убирает дубли, когда алиас
     * совпадает с названием того же магазина.
     */
    private void addKey(Map<String, LinkedHashSet<Store>> index, String rawKey, Store store) {
        String key = normalize(rawKey);
        if (key.isEmpty()) {
            return;
        }
        index.computeIfAbsent(key, ignored -> new LinkedHashSet<>()).add(store);
    }

    /*
     * Приводит название к виду, по которому сравниваем.
     *
     * Locale.ROOT обязателен: toLowerCase() без локали в турецкой
     * локали превращает I в ı, и «IKEA» перестала бы находиться.
     */
    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    /*
     * Неизменяемый снимок каталога.
     *
     * Отдельный record нужен, чтобы индекс и счётчик заменялись одной ссылкой:
     * читатель никогда не увидит новый индекс со старым счётчиком.
     *
     * Параметр byKey: нормализованное название/алиас → магазины
     * Параметр storeCount: сколько магазинов было загружено (для лога при старте)
     */
    private record Catalog(Map<String, List<Store>> byKey, int storeCount) {

        /*
         * Пустой каталог на время до @PostConstruct.
         *
         * Нужен, чтобы поле было инициализировано сразу и не было null
         * даже теоретически до прогрева.
         */
        static Catalog empty() {
            return new Catalog(Map.of(), 0);
        }
    }
}
