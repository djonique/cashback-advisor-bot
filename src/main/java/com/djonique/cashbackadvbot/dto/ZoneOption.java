package com.djonique.cashbackadvbot.dto;

/*
 * Часовой пояс, который пользователь может выбрать в настройках.
 * iana — идентификатор IANA, city — подпись кнопки.
 */
public record ZoneOption(String iana, String city) {
}
