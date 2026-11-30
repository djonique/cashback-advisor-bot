package com.djonique.cashbackadvbot.bot;

import lombok.Getter;

import java.util.Arrays;
import java.util.Optional;

/*
 * Фиксированные суммы доната.
 *
 * Enum, а не список в хендлере, потому что одна и та же тройка «сумма + подпись +
 * callback» нужна в двух местах: при построении клавиатуры и при разборе нажатия.
 * Хранить их рядом — единственный способ не рассинхронизировать кнопку и сумму.
 */
@Getter
public enum FixedDonation {

    DEPOSIT(100, "💵 На додеп (100 ₽)", CallbackData.SUPPORT_100),
    SERVER(299, "🖥 На сервер (299 ₽)", CallbackData.SUPPORT_299),
    CATS(500, "😻 На котят (500 ₽)", CallbackData.SUPPORT_500);

    // Сумма в рублях; в копейки переводит PaymentService.
    private final int amountRub;
    // Подпись на кнопке.
    private final String label;
    // Значение callback_data, по которому узнаём этот вариант.
    private final String callbackData;

    FixedDonation(int amountRub, String label, String callbackData) {
        this.amountRub = amountRub;
        this.label = label;
        this.callbackData = callbackData;
    }

    /*
     * Находит вариант доната по callback-данным.
     *
     * Optional обязателен: callback-данные приходят из клиента и могут быть
     * подделаны или устареть. Возвращать null или бросать исключение
     * означало бы падение обработки нажатия.
     *
     * Параметр callbackData: значение из нажатой кнопки
     */
    public static Optional<FixedDonation> fromCallback(String callbackData) {
        return Arrays.stream(values())
                .filter(donation -> donation.callbackData.equals(callbackData))
                .findFirst();
    }
}
