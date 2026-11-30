package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.bot.TelegramApiExecutor;
import com.djonique.cashbackadvbot.config.PaymentProperties;
import com.djonique.cashbackadvbot.domain.PaymentInbox;
import com.djonique.cashbackadvbot.domain.PaymentInvoice;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.repository.PaymentInvoiceRepository;
import com.djonique.cashbackadvbot.repository.PaymentRepository;
import com.djonique.cashbackadvbot.util.LogUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.telegram.telegrambots.meta.api.methods.invoices.SendInvoice;
import org.telegram.telegrambots.meta.api.objects.payments.LabeledPrice;
import org.telegram.telegrambots.meta.bots.AbsSender;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/*
 * Донаты: выставление счёта, проверка перед оплатой и запись успешного платежа.
 *
 * Жизненный цикл платежа в Telegram состоит из трёх событий, и каждому здесь
 * соответствует метод:
 *
 * - sendFiatInvoice/sendStarsInvoice — бот отправляет счёт и сохраняет
 *       payment_invoice со статусом CREATED;
 * - validatePreCheckout — Telegram спрашивает «подтверждаешь?»,
 *       мы сверяем сумму/валюту/чат/свежесть счёта;
 * - processPayment — приходит successful_payment, и мы
 *       идемпотентно пишем payment.
 *
 * Ключевая идея: доверять можно только своей БД, а не данным из update, поэтому
 * сумма и валюта всегда сверяются с сохранённым счётом.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private static final String DESCRIPTION = "Поддержка проекта «Кешбэк Советник»";
    private static final String FIAT_CURRENCY = "RUB";
    private static final String STARS_CURRENCY = "XTR";
    // Везде написано, что токен должен быть пустым, но работает только, если он НЕ ПУСТОЙ
    private static final String STARS_PROVIDER_TOKEN = "xtr";
    private static final String STARS_PRICE_LABEL = "Донат";
    // Неоплаченный счёт живёт сутки: TTL проверяется в validatePreCheckout.
    private static final Duration INVOICE_TTL = Duration.ofHours(24);

    private final PaymentProperties paymentProperties;
    private final PaymentRepository paymentRepository;
    private final PaymentInvoiceRepository paymentInvoiceRepository;
    private final UserService userService;
    private final TelegramApiExecutor telegramApiExecutor;
    private final Clock clock;

    /*
     * Выставляет счёт в рублях.
     *
     * Telegram принимает суммы в копейках, поэтому умножаем на 100. Делаем это
     * через Math#multiplyExact: при абсурдной сумме будет исключение,
     * а не тихое переполнение int и счёт на неправильные деньги.
     *
     * Параметр chatId: кому выставить счёт
     * Параметр title: заголовок и подпись цены
     * Параметр amountRub: сумма в рублях
     * Параметр sender: бот, через который отправляем
     * Возвращает: true, если Telegram принял счёт
     */
    public boolean sendFiatInvoice(Long chatId, String title, int amountRub, AbsSender sender) {
        int amountMinor;
        try {
            amountMinor = Math.multiplyExact(amountRub, 100);
        } catch (ArithmeticException e) {
            log.error("Некорректная сумма счёта: chatId={}, amountRub={}",
                    LogUtils.maskChatId(chatId), amountRub);
            return false;
        }
        return sendInvoice(chatId, title, title, amountMinor,
                FIAT_CURRENCY, paymentProperties.providerToken(), sender);
    }

    /*
     * Выставляет счёт в Telegram Stars (XTR).
     *
     * Сумма уже в «звёздах», поэтому на 100 не умножаем. Провайдер для звёзд —
     * служебный токен xtr; это особенность Telegram, а не наша настройка.
     *
     * Параметр chatId: кому выставить счёт
     * Параметр title: заголовок счёта
     * Параметр amountStars: сумма в звёздах
     * Параметр sender: бот, через который отправляем
     */
    public boolean sendStarsInvoice(Long chatId, String title, int amountStars, AbsSender sender) {
        return sendInvoice(chatId, title, STARS_PRICE_LABEL, amountStars,
                STARS_CURRENCY, STARS_PROVIDER_TOKEN, sender);
    }

    /*
     * Общая отправка счёта: рубли и звёзды отличаются только валютой,
     * provider_token и подписью цены.
     */
    private boolean sendInvoice(Long chatId,
                                String title,
                                String priceLabel,
                                int amount,
                                String currency,
                                String providerToken,
                                AbsSender sender) {
        String payload = UUID.randomUUID().toString();
        SendInvoice invoice = new SendInvoice();
        invoice.setChatId(chatId.toString());
        invoice.setTitle(title);
        invoice.setDescription(DESCRIPTION);
        invoice.setPayload(payload);
        invoice.setProviderToken(providerToken);
        invoice.setCurrency(currency);
        invoice.setPrices(List.of(new LabeledPrice(priceLabel, amount)));

        PaymentInvoice saved = createInvoice(chatId, payload, amount, currency);
        try {
            telegramApiExecutor.executeWithRetry(sender, s -> s.execute(invoice));
            log.info("Инвойс отправлен: chatId={}, amount={} {}, title={}",
                    LogUtils.maskChatId(chatId), amount, currency, title);
            return true;
        } catch (TelegramApiException e) {
            deleteInvoiceQuietly(saved);
            log.error("Не удалось отправить инвойс: chatId={}, amount={} {}, title={}: {}",
                    LogUtils.maskChatId(chatId), amount, currency, title, LogUtils.sanitize(e));
            return false;
        }
    }

    /*
     * Проверяет PreCheckoutQuery по сохранённому счёту: статус, свежесть
     * (счёт старше 24 часов не подтверждаем), сумма, валюта и плательщик.
     */
    @Transactional(readOnly = true)
    public boolean validatePreCheckout(String payload,
                                       Integer totalAmount,
                                       String currency,
                                       Long payerChatId) {
        if (payload == null || totalAmount == null || currency == null) {
            return false;
        }
        Instant freshAfter = clock.instant().minus(INVOICE_TTL);
        return paymentInvoiceRepository.findByPayload(payload)
                .filter(invoice -> PaymentInvoice.STATUS_CREATED.equals(invoice.getStatus()))
                .filter(invoice -> invoice.getCreatedAt() != null
                        && invoice.getCreatedAt().isAfter(freshAfter))
                .filter(invoice -> Objects.equals(invoice.getAmount(), totalAmount.longValue()))
                .filter(invoice -> currency.equals(invoice.getCurrency()))
                .filter(invoice -> payerChatId != null
                        && payerChatId.equals(invoice.getTelegramChatId()))
                .isPresent();
    }

    /*
     * Атомарно сохраняет платёж. Возвращает false, если платёж с таким
     * telegram_payment_charge_id уже был обработан (повторная доставка update).
     */
    @Transactional
    public boolean registerPayment(Long userId,
                                   String telegramChargeId,
                                   String providerChargeId,
                                   long amount,
                                   String currency,
                                   String invoicePayload) {
        int inserted = paymentRepository.insertIfAbsent(
                userId, telegramChargeId, providerChargeId, invoicePayload, amount, currency);
        if (inserted != 1) {
            return false;
        }
        if (invoicePayload != null) {
            int updated = paymentInvoiceRepository.markPaid(
                    invoicePayload,
                    PaymentInvoice.STATUS_PAID,
                    PaymentInvoice.STATUS_CREATED,
                    clock.instant());
            if (updated == 0) {
                log.warn("Счёт не найден или уже оплачен: payload={}", invoicePayload);
            }
        }
        return true;
    }

    /*
     * Обрабатывает платёж из inbox: находит/создаёт пользователя и идемпотентно
     * записывает платёж. Возвращает true, только если платёж записан впервые.
     * Идемпотентность держится на UNIQUE (telegram_payment_charge_id).
     *
     * @Transactional обязателен: registerPayment вызывается изнутри бина,
     * поэтому его собственная аннотация (self-invocation) не сработает, а
     * native insert ... on conflict требует активной транзакции.
     */
    @Transactional
    public boolean processPayment(PaymentInbox payment) {
        UserRef user = userService.findOrCreate(
                payment.getTelegramChatId(), payment.getUsername());

        return registerPayment(
                user.id(),
                payment.getTelegramChargeId(),
                payment.getProviderChargeId(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getInvoicePayload());
    }

    /*
     * Сохраняет счёт ДО отправки в Telegram.
     *
     * Порядок принципиален: если сначала отправить счёт, а потом упасть на записи,
     * пользователь сможет оплатить счёт, которого мы не знаем, и
     * validatePreCheckout его отклонит. Сначала запись — потом отправка.
     */
    private PaymentInvoice createInvoice(Long chatId, String payload, long amount, String currency) {
        PaymentInvoice invoice = new PaymentInvoice();
        invoice.setPayload(payload);
        invoice.setTelegramChatId(chatId);
        invoice.setAmount(amount);
        invoice.setCurrency(currency);
        invoice.setStatus(PaymentInvoice.STATUS_CREATED);
        invoice.setCreatedAt(clock.instant());
        return paymentInvoiceRepository.save(invoice);
    }

    /*
     * Удаляет счёт, который не удалось отправить.
     *
     * Иначе в payment_invoice копились бы «мёртвые» CREATED-записи,
     * и по ним нельзя было бы отличить реально выставленный счёт от неудачной попытки.
     * Ошибку удаления только логируем: платёж уже не состоится, и падать из-за
     * уборки нельзя.
     */
    private void deleteInvoiceQuietly(PaymentInvoice invoice) {
        if (invoice == null || invoice.getId() == null) {
            return;
        }
        try {
            paymentInvoiceRepository.deleteById(invoice.getId());
        } catch (RuntimeException e) {
            log.warn("Не удалось удалить неотправленный счёт: payload={}", invoice.getPayload());
        }
    }
}
