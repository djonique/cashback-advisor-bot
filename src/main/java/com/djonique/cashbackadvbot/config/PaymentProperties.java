package com.djonique.cashbackadvbot.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/*
 * Настройки платёжного провайдера Telegram.
 *
 * Record выбран, потому что настройки неизменяемы после старта. Токен помечен
 * @NotBlank: без него выставление счёта в рублях невозможно, и лучше
 * узнать об этом при запуске.
 *
 * #toString() не печатает токен — защита от утечки в лог.
 */
@ConfigurationProperties(prefix = "app.telegram.payments")
@Validated
public record PaymentProperties(@NotBlank String providerToken) {

    // Маскирует токен провайдера при логировании.
    @Override
    public String toString() {
        return "PaymentProperties[providerToken=***]";
    }
}
