package com.djonique.cashbackadvbot.config;

import com.djonique.cashbackadvbot.bot.CashbackTelegramBot;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.BotSession;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

/*
 * Регистрация бота в Telegram при старте приложения.
 *
 * @ConditionalOnProperty позволяет поднять контекст без реального бота —
 * например, в тестах или при локальной работе только с БД. По умолчанию
 * регистрация включена, чтобы продовый запуск не требовал лишней настройки.
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(prefix = "app.telegram", name = "registration-enabled",
        havingValue = "true", matchIfMissing = true)
public class BotConfig {

    /*
     * Создаёт API-клиент Telegram.
     *
     * DefaultBotSession — long-polling: бот сам опрашивает Telegram,
     * поэтому не нужен публичный HTTPS-адрес и вебхук. Для пет-проекта это проще
     * и дешевле, чем поднимать вебхук.
     */
    @Bean
    public TelegramBotsApi telegramBotsApi() throws TelegramApiException {
        return new TelegramBotsApi(DefaultBotSession.class);
    }

    /*
     * Регистрирует бота при старте приложения.
     *
     * ApplicationRunner выполняется после поднятия контекста, когда все
     * бины готовы. Сессия сохраняется в боте через bindSession, чтобы её
     * можно было корректно остановить при завершении.
     *
     * Ошибка регистрации превращается в IllegalStateException: без бота
     * приложение бессмысленно, и лучше упасть на старте с понятным сообщением,
     * чем работать «вхолостую».
     */
    @Bean
    public ApplicationRunner botRegistrationRunner(TelegramBotsApi botsApi, CashbackTelegramBot bot) {
        return args -> {
            try {
                BotSession session = botsApi.registerBot(bot);
                bot.bindSession(session);
                log.info("Telegram-бот зарегистрирован: {}", bot.getBotUsername());
            } catch (TelegramApiException e) {
                throw new IllegalStateException(
                        "Не удалось зарегистрировать Telegram-бота. Проверьте TELEGRAM_BOT_TOKEN", e);
            }
        };
    }
}
