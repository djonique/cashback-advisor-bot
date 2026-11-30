package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.bot.PaymentNotifier;
import com.djonique.cashbackadvbot.domain.PaymentInbox;
import com.djonique.cashbackadvbot.util.LogUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;

/*
 * Fallback-обработка платежей, которые не удалось разобрать сразу.
 * processPayment идемпотентен, поэтому повторный вызов безопасен.
 *
 * Отдельного учёта попыток нет: платёж без processed_at просто попадает
 * в следующую выборку. При ~10 донатах в день этого достаточно, а одна
 * «отравленная» запись не блокирует остальные — батч 200 это ~20 дней донатов.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentInboxProcessor {

    private final PaymentInboxService paymentInboxService;
    private final PaymentService paymentService;
    private final PaymentNotifier paymentNotifier;

    /*
     * Периодический разбор очереди (каждые 5 минут после окончания прошлого прохода).
     *
     * fixedDelay, а не fixedRate: следующий проход отсчитывается
     * от завершения предыдущего, поэтому два разбора не наложатся друг на друга,
     * даже если БД тормозила. Пустая очередь — дешёвый выход без обработки.
     */
    @Scheduled(fixedDelay = 300_000)
    public void processPending() {
        List<PaymentInbox> pending = paymentInboxService.findPending();
        if (pending.isEmpty()) {
            return;
        }

        log.info("Inbox: платежей к обработке: {}", pending.size());
        for (PaymentInbox inbox : pending) {
            processOne(inbox);
        }
    }

    /*
     * Обрабатывает один платёж из очереди.
     *
     * Два независимых шага с разной реакцией на ошибку:
     *
     * - учёт платежа упал — не ставим processed_at, следующий проход
     *       попробует снова (деньги уже списаны, терять событие нельзя);
     * - учёт прошёл, а отметка/благодарность упала — платёж уже записан,
     *       поэтому просто логируем и идём дальше, не дублируя начисление.
     */
    private void processOne(PaymentInbox inbox) {
        boolean registered;
        try {
            registered = paymentService.processPayment(inbox);
        } catch (RuntimeException e) {
            // processed_at не ставим: следующий проход повторит обработку.
            log.error("Inbox: платёж не учтён, повторю позже: id={}, chargeId={}: {}",
                    inbox.getId(), inbox.getTelegramChargeId(), LogUtils.sanitize(e));
            return;
        }

        try {
            paymentInboxService.markProcessed(inbox.getId());
        } catch (RuntimeException e) {
            // Платёж уже учтён; отметку поставит следующий проход.
            log.error("Inbox: платёж учтён, но отметка не сохранена: id={}, chargeId={}: {}",
                    inbox.getId(), inbox.getTelegramChargeId(), LogUtils.sanitize(e));
        }

        // false — платёж уже был записан раньше (повторная доставка).
        if (registered) {
            sendThanksQuietly(inbox);
        }

        log.info("Inbox: платёж обработан: id={}, chargeId={}, registered={}",
                inbox.getId(), inbox.getTelegramChargeId(), registered);
    }

    /*
     * Платёж уже учтён, поэтому сбой Telegram не должен прерывать разбор
     * остальной пачки: пользователь увидит благодарность при следующем
     * обращении, а деньги в любом случае записаны.
     */
    private void sendThanksQuietly(PaymentInbox inbox) {
        try {
            paymentNotifier.sendThanks(inbox.getTelegramChatId(),
                    inbox.getCurrency(), inbox.getTelegramChargeId());
        } catch (RuntimeException e) {
            log.error("Inbox: не удалось отправить благодарность: id={}, chargeId={}: {}",
                    inbox.getId(), inbox.getTelegramChargeId(), LogUtils.sanitize(e));
        }
    }
}
