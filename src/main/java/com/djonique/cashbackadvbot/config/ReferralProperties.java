package com.djonique.cashbackadvbot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/*
 * Реферальные ссылки банков для раздела «Оформить новую карту».
 *
 * Ссылки приходят из конфигурации, а не из кода: партнёрские программы меняются,
 * и обновление не должно требовать новой сборки. Поля могут быть null,
 * если банк ещё не подключён — хендлер это учитывает.
 */
@ConfigurationProperties(prefix = "app.referral")
public record ReferralProperties(
        String tbank,
        String alfa,
        String vtb,
        String ozon,
        String yandex,
        String wb) {
}
