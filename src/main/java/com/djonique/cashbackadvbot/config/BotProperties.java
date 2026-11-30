package com.djonique.cashbackadvbot.config;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/*
 * Настройки Telegram-бота из application.yml (префикс app.telegram).
 *
 * @Validated + @NotBlank превращают отсутствующий токен в понятную
 * ошибку старта, а не в загадочный 401 при первом сообщении.
 *
 * #toString() переопределён намеренно: если объект случайно попадёт в лог,
 * токен не должен оказаться в тексте.
 */
@ConfigurationProperties(prefix = "app.telegram")
@Validated
@Getter
@Setter
public class BotProperties {

    @NotBlank
    private String botToken;

    @NotBlank
    private String botUsername;

    // Печатает только имя бота — токен в лог попадать не должен.
    @Override
    public String toString() {
        return "BotProperties{botUsername='" + botUsername + "'}";
    }
}
