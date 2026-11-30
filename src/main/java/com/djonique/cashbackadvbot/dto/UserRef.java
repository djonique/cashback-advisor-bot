package com.djonique.cashbackadvbot.dto;

/*
 * Снимок пользователя без утечки JPA-сущности в слой бота.
 *
 * timezone и notificationsEnabled заполняются тем же upsert-запросом, что
 * находит/создаёт пользователя. Благодаря этому главное меню и экран мастера
 * не делают отдельный SELECT в app_user на каждый callback.
 *
 * Параметр id: первичный ключ app_user (нужен для выборов и состояния)
 * Параметр telegramChatId: чат Telegram — адрес для ответа
 * Параметр timeZone: IANA-зона пользователя; в ней считается текущий месяц
 * Параметр notificationsEnabled: включены ли ежемесячные напоминания
 */
public record UserRef(Long id,
                      Long telegramChatId,
                      String timeZone,
                      boolean notificationsEnabled) {

    /*
     * Возвращает копию с новой зоной, не меняя исходный объект.
     *
     * record неизменяемый, поэтому «изменение» — это создание нового значения.
     * Так удобно отдать актуальный снимок в клавиатуру сразу после смены настроек,
     * не перечитывая пользователя из БД.
     */
    public UserRef withTimeZone(String zone) {
        return new UserRef(id, telegramChatId, zone, notificationsEnabled);
    }

    /*
     * Возвращает копию с новым флагом напоминаний.
     *
     * Нужен после переключения «включить/выключить»: экран настроек должен сразу
     * показать новое состояние кнопки, не делая повторный SELECT.
     */
    public UserRef withNotifications(boolean enabled) {
        return new UserRef(id, telegramChatId, timeZone, enabled);
    }
}
