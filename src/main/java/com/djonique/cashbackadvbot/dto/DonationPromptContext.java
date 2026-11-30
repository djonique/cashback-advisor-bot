package com.djonique.cashbackadvbot.dto;

/*
 * Контекст состояния ENTERING_DONATION_AMOUNT.
 *
 * Хранит id сообщения-приглашения «Введите сумму», чтобы после отправки счёта
 * удалить именно его и не оставлять в чате устаревшую подсказку.
 *
 * Параметр promptMessageId: id сообщения бота с просьбой ввести сумму
 */
public record DonationPromptContext(Integer promptMessageId) {
}
