package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.bot.PaymentNotifier;
import com.djonique.cashbackadvbot.domain.PaymentInbox;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/*
 * Тесты фонового разбора очереди платежей (PaymentInboxProcessor).
 *
 * Здесь важна не столько «счастливая» обработка, сколько поведение при сбоях:
 *
 * - ошибка учёта платежа оставляет строку необработанной — деньги уже
 *       списаны, событие нельзя терять;
 * - ошибка благодарности не должна отменять уже записанный платёж;
 * - одна «отравленная» запись не блокирует остальные.
 */
@ExtendWith(MockitoExtension.class)
class PaymentInboxProcessorTest {

    @Mock
    private PaymentInboxService paymentInboxService;

    @Mock
    private PaymentService paymentService;

    @Mock
    private PaymentNotifier paymentNotifier;

    @InjectMocks
    private PaymentInboxProcessor processor;

    // Первая обработка платежа: учитываем, ставим отметку и благодарим.
    @Test
    void shouldMarkProcessedAndThank_whenPaymentRegisteredFirstTime() {
        PaymentInbox inbox = inbox(10L, 555L, "charge-1", "RUB");
        when(paymentInboxService.findPending()).thenReturn(List.of(inbox));
        when(paymentService.processPayment(inbox)).thenReturn(true);

        processor.processPending();

        verify(paymentInboxService).markProcessed(10L);
        verify(paymentNotifier).sendThanks(555L, "RUB", "charge-1");
    }

    /*
     * Платёж уже был записан (повторная доставка update). Отмечаем обработанным,
     * но не благодарим второй раз — иначе пользователь получит два «спасибо».
     */
    @Test
    void shouldMarkProcessedWithoutThanks_whenPaymentWasAlreadyRegistered() {
        PaymentInbox inbox = inbox(10L, 555L, "charge-1", "RUB");
        when(paymentInboxService.findPending()).thenReturn(List.of(inbox));
        when(paymentService.processPayment(inbox)).thenReturn(false);

        processor.processPending();

        verify(paymentInboxService).markProcessed(10L);
        verifyNoInteractions(paymentNotifier);
    }

    /*
     * Учёт упал (например, БД недоступна) — отметку не ставим. Следующий проход
     * повторит попытку; потерять уже оплаченный платёж нельзя.
     */
    @Test
    void shouldKeepInboxUnprocessed_whenProcessingFails() {
        PaymentInbox inbox = inbox(10L, 555L, "charge-1", "RUB");
        when(paymentInboxService.findPending()).thenReturn(List.of(inbox));
        when(paymentService.processPayment(inbox)).thenThrow(new RuntimeException("db is down"));

        processor.processPending();

        // processed_at не ставим: следующий проход повторит обработку.
        verify(paymentInboxService, never()).markProcessed(anyLong());
        verifyNoInteractions(paymentNotifier);
    }

    /*
     * Сбой одного платежа не должен прерывать пачку: здоровый платёж
     * обрабатывается и отмечается.
     */
    @Test
    void shouldContinueWithNextPayment_whenOneFails() {
        PaymentInbox broken = inbox(10L, 555L, "charge-1", "RUB");
        PaymentInbox healthy = inbox(11L, 666L, "charge-2", "XTR");
        when(paymentInboxService.findPending()).thenReturn(List.of(broken, healthy));
        when(paymentService.processPayment(broken)).thenThrow(new RuntimeException("boom"));
        when(paymentService.processPayment(healthy)).thenReturn(true);

        processor.processPending();

        verify(paymentInboxService, never()).markProcessed(10L);
        verify(paymentInboxService).markProcessed(11L);
        verify(paymentNotifier).sendThanks(666L, "XTR", "charge-2");
    }

    /*
     * Telegram может не принять благодарность. Платёж к этому моменту уже
     * записан, поэтому просто идём дальше, не отмечая его повторно.
     */
    @Test
    void shouldContinueWithNextPayment_whenThanksDeliveryFails() {
        PaymentInbox first = inbox(10L, 555L, "charge-1", "RUB");
        PaymentInbox second = inbox(11L, 666L, "charge-2", "RUB");
        when(paymentInboxService.findPending()).thenReturn(List.of(first, second));
        when(paymentService.processPayment(first)).thenReturn(true);
        when(paymentService.processPayment(second)).thenReturn(true);
        doThrow(new RuntimeException("telegram is down"))
                .when(paymentNotifier).sendThanks(555L, "RUB", "charge-1");

        processor.processPending();

        // Платёж уже учтён: сбой уведомления не должен прерывать разбор пачки.
        verify(paymentInboxService).markProcessed(10L);
        verify(paymentInboxService).markProcessed(11L);
        verify(paymentNotifier).sendThanks(666L, "RUB", "charge-2");
    }

    // Пустая очередь — дешёвый выход без обращений к платёжным сервисам.
    @Test
    void shouldNotTouchAnything_whenNoPendingPayments() {
        when(paymentInboxService.findPending()).thenReturn(List.of());

        processor.processPending();

        verifyNoInteractions(paymentService, paymentNotifier);
        verify(paymentInboxService, never()).markProcessed(anyLong());
    }

    /*
     * Собирает строку очереди с минимальным набором полей, который читает
     * обработчик.
     */
    private PaymentInbox inbox(Long id, Long chatId, String chargeId, String currency) {
        PaymentInbox inbox = new PaymentInbox();
        inbox.setId(id);
        inbox.setTelegramChatId(chatId);
        inbox.setTelegramChargeId(chargeId);
        inbox.setCurrency(currency);
        inbox.setAmount(10_000L);
        return inbox;
    }
}
