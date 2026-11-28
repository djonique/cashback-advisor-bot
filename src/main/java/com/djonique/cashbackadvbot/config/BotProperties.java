package com.djonique.cashbackadvbot.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.telegram")
@Validated
@Getter
@Setter
public class BotProperties {

    @NotBlank
    private String botToken;

    @NotBlank
    private String botUsername;

    /*
     * HTTPS-адрес страницы Mini App, которая определяет часовой пояс телефона.
     * Пустая строка отключает кнопку автоопределения: остаются кнопки городов.
     */
    @Pattern(regexp = "^$|^https://.+", message = "mini-app-url должен начинаться с https://")
    private String miniAppUrl = "";

    public boolean hasMiniApp() {
        return miniAppUrl != null && miniAppUrl.startsWith("https://");
    }

    @Override
    public String toString() {
        return "BotProperties{botUsername='" + botUsername + "'}";
    }
}
