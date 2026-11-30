package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.domain.PaymentInbox;
import com.djonique.cashbackadvbot.repository.PaymentInboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/*
 * Запись и чтение очереди сырых платежей (payment_inbox).
 *
 * Сервис намеренно тонкий: он только фиксирует факт оплаты и отмечает обработку.
 * Вся бизнес-логика — в PaymentService, чтобы повторный проход фоновой
 * задачи использовал тот же код, что и мгновенная обработка.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentInboxService {

    private final PaymentInboxRepository paymentInboxRepository;

    /*
     * Сохраняет платёж в inbox идемпотентно: повторный вызов с тем же
     * telegramChargeId вернёт уже существующую запись.
     */
    @Transactional
    public PaymentInbox save(Long chatId,
                             String username,
                             String chargeId,
                             String providerChargeId,
                             long amount,
                             String currency,
                             String invoicePayload) {
        int inserted = paymentInboxRepository.insertIfAbsent(
                chargeId, chatId, username, invoicePayload, providerChargeId, amount, currency);

        PaymentInbox inbox = paymentInboxRepository.findByTelegramChargeId(chargeId)
                .orElseThrow(() -> new IllegalStateException(
                        "Не удалось прочитать payment_inbox для chargeId=" + chargeId));

        log.info("Платёж зафиксирован в inbox: id={}, chargeId={}, inserted={}",
                inbox.getId(), chargeId, inserted);
        return inbox;
    }

    /*
     * Пачка платежей, которые ещё не обработаны.
     *
     * Ограничение в 200 строк и сортировка по времени поступления дают
     * предсказуемую работу: сначала самые старые, пачка не растёт бесконечно,
     * а «отравленная» запись не блокирует остальные (она просто останется
     * в начале следующей выборки).
     */
    @Transactional(readOnly = true)
    public List<PaymentInbox> findPending() {
        return paymentInboxRepository.findTop200ByProcessedAtIsNullOrderByReceivedAtAsc();
    }

    /*
     * Ставит отметку «платёж разобран».
     *
     * Ничего не делает, если отметка уже стоит: это нормальная ситуация при
     * повторной доставке update или при гонке мгновенной и фоновой обработки.
     *
     * Параметр inboxId: id строки в payment_inbox
     */
    @Transactional
    public void markProcessed(Long inboxId) {
        int updated = paymentInboxRepository.markProcessed(inboxId);
        if (updated == 0) {
            log.debug("Платёж inbox уже обработан: id={}", inboxId);
        }
    }
}
