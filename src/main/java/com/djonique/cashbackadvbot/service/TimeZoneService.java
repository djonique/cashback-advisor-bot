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
 * месяц» и «когда приходит напоминание». Системная зона JVM не используется:
 * в Docker она обычно UTC, и месяц переключался бы не в ту полночь.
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
     * любую корректную IANA-зону (например, если появится Mini App
     * с автоопределением зоны с телефона).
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

    public List<ZoneOption> options() {
        return OPTIONS;
    }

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
     */
    @Transactional(readOnly = true)
    public String zoneLabel(Long userId) {
        return appUserRepository.findById(userId)
                .map(AppUser::getTimezone)
                .map(this::zoneLabel)
                .orElseGet(() -> CITY_BY_ZONE.get(FALLBACK_ZONE_ID));
    }

    /*
     * Та же подпись, но по уже известной зоне: экран мастера получает её
     * из UserRef и не делает лишний SELECT в app_user.
     */
    public String zoneLabel(String iana) {
        return isValid(iana)
                ? CITY_BY_ZONE.getOrDefault(iana, iana)
                : CITY_BY_ZONE.get(FALLBACK_ZONE_ID);
    }

    @Transactional
    public String setZone(Long userId, String iana) {
        if (!isValid(iana)) {
            throw new ValidationException("Неизвестный часовой пояс");
        }
        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(() -> new ValidationException("Пользователь не найден"));
        user.setTimezone(iana);
        log.info("Часовой пояс изменён: userId={}, zone={}", userId, iana);
        return iana;
    }

    @Transactional(readOnly = true)
    public String currentMonth(Long userId) {
        return currentMonth(zoneOf(userId));
    }

    public String currentMonth(ZoneId zone) {
        return YearMonth.now(clock.withZone(zone)).toString();
    }

    /*
     * Название месяца для текста уведомления: "2026-12" -> "декабрь".
     */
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

    public ZoneId resolve(String iana) {
        return parse(iana).orElse(FALLBACK_ZONE);
    }

    public static boolean isValid(String iana) {
        return parse(iana).isPresent();
    }

    private static Optional<ZoneId> parse(String iana) {
        // Смещения вида "+03:00" отвергаем: они не учитывают историю и правила.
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
