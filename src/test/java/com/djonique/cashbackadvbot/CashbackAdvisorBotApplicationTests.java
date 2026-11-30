package com.djonique.cashbackadvbot;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/*
 * Дымовой тест: приложение должно поднимать Spring-контекст целиком.
 *
 * Регистрация реального бота отключена, токены подставлены фиктивные — тест
 * проверяет только сборку бинов, конфигурацию и миграции Flyway. Именно здесь
 * ловится большинство ошибок wiring'а: забытый бин, циклическая зависимость,
 * неверный префикс настроек.
 */
@Tag("integration")
@ActiveProfiles("local")
@SpringBootTest(properties = {
        "telegrambots.enabled=false",
        "app.telegram.registration-enabled=false",
        "app.telegram.bot-token=test-token",
        "app.telegram.bot-username=TestCashbackBot",
        "app.telegram.payments.provider-token=live-provider-token"
})
class CashbackAdvisorBotApplicationTests {

    // Контекст загрузился — значит все зависимости и настройки согласованы.
    @Test
    void contextLoads() {
    }

}
