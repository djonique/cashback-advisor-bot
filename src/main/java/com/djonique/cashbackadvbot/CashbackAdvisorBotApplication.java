package com.djonique.cashbackadvbot;

import com.djonique.cashbackadvbot.config.BotProperties;
import com.djonique.cashbackadvbot.config.PaymentProperties;
import com.djonique.cashbackadvbot.config.ReferralProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

// Точка входа приложения: поднимает Spring Boot и запускает бота.
@SpringBootApplication
// Планировщик: ежемесячные напоминания и разбор очереди платежей
@EnableScheduling
// Типизированные настройки как бины
@EnableConfigurationProperties({BotProperties.class, ReferralProperties.class, PaymentProperties.class})
public class CashbackAdvisorBotApplication {

    public static void main(String[] args) {
        SpringApplication.run(CashbackAdvisorBotApplication.class, args);
    }
}
