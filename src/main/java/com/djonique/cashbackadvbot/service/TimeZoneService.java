package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.domain.AppUser;
import com.djonique.cashbackadvbot.dto.ZoneOption;
import com.djonique.cashbackadvbot.exception.ValidationException;
import com.djonique.cashbackadvbot.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/*
 * Часовой пояс пользователя — единственный источник правды для «какой сейчас
 * месяц» и «когда приходит напоминание».
 *
 * Системная зона JVM здесь не используется: в Docker она обычно UTC, и у пользователя
 * во Владивостоке месяц переключался бы на 7 часов позже, чем нужно. Все «сейчас»
 * считаются через бин Clock с зоной пользователя, поэтому этот класс —
 * единственное место, где разрешено знать про Europe/Moscow (как fallback).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TimeZoneService {

    public static final String FALLBACK_ZONE_ID = "Europe/Moscow";
    public static final ZoneId FALLBACK_ZONE = ZoneId.of(FALLBACK_ZONE_ID);

    private static final Locale RUSSIAN = Locale.of("ru");

    /*
     * Зоны РФ: с 2014 года перехода на летнее время нет, поэтому смещения
     * фиксированы. Список нужен только для кнопок выбора — в БД можно хранить
     * любую корректную IANA-зону.
     */
    private static final List<ZoneOption> OPTIONS = List.of(
            new ZoneOption("Europe/Kaliningrad", "Калининград"),
            new ZoneOption("Europe/Moscow", "Москва"),
            new ZoneOption("Europe/Samara", "Самара"),
            new ZoneOption("Asia/Yekaterinburg", "Екатеринбург"),
            new ZoneOption("Asia/Omsk", "Омск"),
            new ZoneOption("Asia/Krasnoyarsk", "Красноярск"),
            new ZoneOption("Asia/Irkutsk", "Иркутск"),
            new ZoneOption("Asia/Yakutsk", "Якутск"),
            new ZoneOption("Asia/Vladivostok", "Владивосток"),
            new ZoneOption("Asia/Magadan", "Магадан"),
            new ZoneOption("Asia/Kamchatka", "Камчатка"));

    private static final Map<String, String> CITY_BY_ZONE = OPTIONS.stream()
            .collect(Collectors.toMap(ZoneOption::iana, ZoneOption::city));

    private final AppUserRepository appUserRepository;
    private final Clock clock;

    /*
     * Список зон для кнопок выбора в настройках.
     *
     * Возвращаем неизменяемый список: это константа, и случайное изменение
     * из хендлера сломало бы клавиатуру всем пользователям до перезапуска.
     */
    public List<ZoneOption> options() {
        return OPTIONS;
    }

    /*
     * Зона пользователя по его id.
     *
     * Читает app_user.timezone и разбирает IANA-строку. Если строки нет,
     * она пустая или битая — возвращаем Москву. Отсюда и ниже fallback означает:
     * «пользователь увидит хоть какое-то разумное поведение, а не 500».
     *
     * Параметр userId: id пользователя в app_user
     * Возвращает: зона пользователя либо #FALLBACK_ZONE
     */
    @Transactional(readOnly = true)
    public ZoneId zoneOf(Long userId) {
        return appUserRepository.findById(userId)
                .map(AppUser::getTimezone)
                .flatMap(TimeZoneService::parse)
                .orElse(FALLBACK_ZONE);
    }

    /*
     * Подпись для кнопки: город из справочника, а для зоны вне справочника —
     * сам IANA-идентификатор. Мусор в колонке не должен ронять интерфейс.
     * Зона приходит из UserRef, поэтому лишний SELECT в app_user не нужен.
     */
    public String zoneLabel(String iana) {
        return isValid(iana)
                ? CITY_BY_ZONE.getOrDefault(iana, iana)
                : CITY_BY_ZONE.get(FALLBACK_ZONE_ID);
    }

    /*
     * Сохраняет новую зону пользователя.
     *
     * Сначала проверяем зону, потом идём в БД: невалидный ввод (например, из
     * подделанного callback) не должен даже начинать транзакцию с записью.
     * Смена зоны задним числом влияет и на «текущий месяц»: если у пользователя
     * был ноябрь, а в новой зоне уже декабрь, выборы станут декабрьскими —
     * это ожидаемо и описано в DOMAIN.md.
     *
     * Параметр iana: идентификатор IANA, например Asia/Vladivostok
     * Бросает ValidationException: если зона неизвестна или пользователь не найден
     */
    @Transactional
    public void setZone(Long userId, String iana) {
        if (!isValid(iana)) {
            throw new ValidationException("Неизвестный часовой пояс");
        }
        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(() -> new ValidationException("Пользователь не найден"));
        user.setTimezone(iana);
        log.info("Часовой пояс изменён: userId={}, zone={}", userId, iana);
    }

    /*
     * Текущий месяц пользователя в формате YYYY-MM.
     *
     * Это источник правды для всех фильтров по year_month. Важно, что
     * месяц считается в зоне пользователя, а не в зоне сервера: иначе 1-го числа
     * у жителя Камчатки бот ещё показывал бы прошлый месяц.
     *
     * Параметр userId: id пользователя
     * Возвращает: месяц в его зоне
     */
    @Transactional(readOnly = true)
    public String currentMonth(Long userId) {
        return currentMonth(zoneOf(userId));
    }

    /*
     * Текущий месяц в конкретной зоне.
     *
     * Отдельная перегрузка нужна планировщику: он обходит зоны и не должен делать
     * по SELECT на каждого пользователя, чтобы узнать «какой у них месяц».
     *
     * Параметр zone: зона, в которой считается месяц
     */
    public String currentMonth(ZoneId zone) {
        return YearMonth.now(clock.withZone(zone)).toString();
    }

    // Название месяца для текста уведомления: "2026-12" -> "декабрь".
    public String monthName(String yearMonth) {
        return YearMonth.parse(yearMonth)
                .getMonth()
                .getDisplayName(TextStyle.FULL_STANDALONE, RUSSIAN)
                .toLowerCase(RUSSIAN);
    }

    /*
     * Зоны, в которых есть кому слать напоминание. Рассылка идёт по ним, а не
     * по захардкоженному списку: если в БД появится зона вне справочника,
     * она всё равно получит напоминание.
     */
    @Transactional(readOnly = true)
    public List<String> activeZoneIds() {
        List<String> zones = appUserRepository.findNotifiableTimezones();
        return zones.isEmpty() ? List.of(FALLBACK_ZONE_ID) : zones;
    }

    /*
     * Превращает IANA-строку в зону, подставляя Москву при любой проблеме.
     *
     * Нужен для данных, которые уже лежат в БД: там может оказаться старая или
     * опечатанная зона. Падать из-за одной кривой строки нельзя — от этого зависит
     * работа всего планировщика.
     */
    public ZoneId resolve(String iana) {
        return parse(iana).orElse(FALLBACK_ZONE);
    }

    /*
     * Проверяет, что строка — существующая IANA-зона.
     *
     * Используется при вводе от пользователя (кнопка города, Mini App), чтобы
     * не сохранить в БД мусор, который потом придётся чинить миграцией.
     */
    public static boolean isValid(String iana) {
        return parse(iana).isPresent();
    }

    /*
     * Разбор IANA-строки без исключений.
     *
     * Смещения вида +03:00 отвергаем: они не учитывают историю и правила
     * переходов, а требуются только стабильные идентификаторы вроде
     * Europe/Moscow. Требование «есть слэш» — дешёвый фильтр, который
     * заодно отсекает случайные слова.
     */
    private static Optional<ZoneId> parse(String iana) {
        if (iana == null || iana.isBlank() || !iana.contains("/")) {
            return Optional.empty();
        }
        try {
            return Optional.of(ZoneId.of(iana));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
