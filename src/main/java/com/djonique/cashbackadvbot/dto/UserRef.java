package com.djonique.cashbackadvbot.dto;

/*
 * Снимок пользователя без утечки JPA-сущности в слой бота.
 *
 * timezone и notificationsEnabled заполняются тем же upsert-запросом, что
 * находит/создаёт пользователя. Благодаря этому главное меню и экран мастера
 * не делают отдельный SELECT в app_user на каждый callback.
 */
public record UserRef(Long id,
                      Long telegramChatId,
                      String timeZone,
                      boolean notificationsEnabled) {

    public UserRef withTimeZone(String zone) {
        return new UserRef(id, telegramChatId, zone, notificationsEnabled);
    }

    public UserRef withNotifications(boolean enabled) {
        return new UserRef(id, telegramChatId, timeZone, enabled);
    }
}
