package com.djonique.cashbackadvbot.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class TimeConfig {

    /*
     * Единый источник времени для расчёта месяца и рассылки.
     * Зона бина — только fallback: для каждого пользователя время считается
     * в его собственной зоне через Clock.withZone(...).
     *
     * Бин нужен ещё и для тестов: Clock.fixed(...) делает проверки границы
     * месяца детерминированными, без ожидания реальной полуночи.
     */
    @Bean
    public Clock appClock() {
        return Clock.system(ZoneId.of("Europe/Moscow"));
    }
}
