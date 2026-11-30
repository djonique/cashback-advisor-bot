package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.bot.TelegramApiExecutor;
import com.djonique.cashbackadvbot.config.PaymentProperties;
import com.djonique.cashbackadvbot.domain.PaymentInbox;
import com.djonique.cashbackadvbot.domain.PaymentInvoice;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.repository.PaymentInvoiceRepository;
import com.djonique.cashbackadvbot.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.telegram.telegrambots.meta.api.methods.invoices.SendInvoice;
import org.telegram.telegrambots.meta.bots.AbsSender;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/*
 * Тесты PaymentService: жизненный цикл счёта и учёт платежа.
 *
 * Платёжный код ошибается дорого, поэтому здесь зафиксированы четыре правила:
 *
 * - валюта и сумма уходят в Telegram в тех же единицах, что и в БД
 *       (копейки/центы, а не рубли);
 * - счёт, который Telegram не принял, не остаётся «висящим» в БД;
 * - pre_checkout_query сверяется с сохранённым счётом — сумму и
 *       валюту нельзя подменить на клиенте;
 * - повторная доставка successful_payment не создаёт второй платёж.
 */
@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private AbsSender sender;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentInvoiceRepository paymentInvoiceRepository;

    @Mock
    private UserService userService;

    private PaymentService paymentService;

    /*
     * Сервис собирается вручную, а не через @InjectMocks: так видно
     * все зависимости, включая реальный TelegramApiExecutor и системные
     * часы, которые в этих тестах не подменяются.
     */
    @BeforeEach
    void setUp() {
        paymentService = new PaymentService(
                new PaymentProperties("live-provider-token"),
                paymentRepository,
                paymentInvoiceRepository,
                userService,
                new TelegramApiExecutor(),
                Clock.systemUTC());
    }

    /*
     * Счёт в Stars: валюта XTR, сумма — в звёздах, а
     * provider_token обязан быть непустым. Именно пустой токен
     * приводил к отказу Telegram при отправке.
     */
    @Test
    void shouldSendStarsInvoice() throws TelegramApiException {
        stubSavedInvoice();
        boolean sent = paymentService.sendStarsInvoice(123L, "Донат", 100, sender);

        assertThat(sent).isTrue();

        ArgumentCaptor<SendInvoice> captor = ArgumentCaptor.forClass(SendInvoice.class);
        verify(sender).execute(captor.capture());

        SendInvoice invoice = captor.getValue();
        assertThat(invoice.getChatId()).isEqualTo("123");
        assertThat(invoice.getTitle()).isEqualTo("Донат");
        assertThat(invoice.getDescription()).isEqualTo("Поддержка проекта «Кешбэк Советник»");
        assertThat(invoice.getCurrency()).isEqualTo("XTR");
        // Для XTR нужен непустой provider_token: пустой приводил к отказу Telegram.
        assertThat(invoice.getProviderToken()).isEqualTo("xtr");
        assertThat(invoice.getPayload()).isNotBlank();
        assertThat(invoice.getPrices()).singleElement()
                .satisfies(price -> {
                    assertThat(price.getLabel()).isEqualTo("Донат");
                    assertThat(price.getAmount()).isEqualTo(100);
                });
    }

    /*
     * Счёт в рублях: сумма 100 ₽ должна уйти как 10 000 копеек. Если ошибиться
     * с множителем, пользователь увидит цену в 100 раз меньше или больше.
     */
    @Test
    void shouldSendFiatInvoiceWithPriceInKopecks() throws TelegramApiException {
        stubSavedInvoice();
        boolean sent = paymentService.sendFiatInvoice(123L, "Донат 100 руб", 100, sender);

        assertThat(sent).isTrue();

        ArgumentCaptor<SendInvoice> captor = ArgumentCaptor.forClass(SendInvoice.class);
        verify(sender).execute(captor.capture());

        SendInvoice invoice = captor.getValue();
        assertThat(invoice.getChatId()).isEqualTo("123");
        assertThat(invoice.getTitle()).isEqualTo("Донат 100 руб");
        assertThat(invoice.getDescription()).isEqualTo("Поддержка проекта «Кешбэк Советник»");
        assertThat(invoice.getCurrency()).isEqualTo("RUB");
        assertThat(invoice.getProviderToken()).isEqualTo("live-provider-token");
        assertThat(invoice.getPayload()).isNotBlank();
        assertThat(invoice.getPrices()).singleElement()
                .satisfies(price -> {
                    assertThat(price.getLabel()).isEqualTo("Донат 100 руб");
                    assertThat(price.getAmount()).isEqualTo(10_000);
                });
    }

    /*
     * Telegram не принял счёт — метод возвращает false и удаляет
     * сохранённую строку. Иначе в БД копились бы счета, которые пользователь
     * никогда не увидит, а payload остался бы «валидным».
     */
    @Test
    void shouldReturnFalse_whenTelegramApiFails_andDeleteStoredInvoice() throws TelegramApiException {
        stubSavedInvoice();
        when(sender.execute(any(SendInvoice.class)))
                .thenThrow(new TelegramApiException("fail"));

        assertThat(paymentService.sendStarsInvoice(123L, "Донат", 100, sender)).isFalse();

        ArgumentCaptor<PaymentInvoice> captor = ArgumentCaptor.forClass(PaymentInvoice.class);
        verify(paymentInvoiceRepository).save(captor.capture());
        verify(paymentInvoiceRepository).deleteById(42L);
        assertThat(captor.getValue().getTelegramChatId()).isEqualTo(123L);
        assertThat(captor.getValue().getCurrency()).isEqualTo("XTR");
        assertThat(captor.getValue().getAmount()).isEqualTo(100L);
    }

    /*
     * В БД фиатный счёт хранится в копейках и получает статус CREATED.
     * Статус нужен, чтобы markPaid мог перевести его в PAID
     * ровно один раз.
     */
    @Test
    void shouldStoreFiatInvoiceInKopecks() {
        stubSavedInvoice();
        paymentService.sendFiatInvoice(123L, "Донат 100 руб", 100, sender);

        ArgumentCaptor<PaymentInvoice> captor = ArgumentCaptor.forClass(PaymentInvoice.class);
        verify(paymentInvoiceRepository).save(captor.capture());
        assertThat(captor.getValue().getAmount()).isEqualTo(10_000L);
        assertThat(captor.getValue().getCurrency()).isEqualTo("RUB");
        assertThat(captor.getValue().getStatus()).isEqualTo(PaymentInvoice.STATUS_CREATED);
    }

    /*
     * pre_checkout_query — единственная точка, где можно отклонить
     * платёж до списания денег. Проверяются все поля: payload, сумма, валюта
     * и chatId. Любое расхождение — отказ.
     */
    @Test
    void shouldValidatePrecheckoutAgainstStoredInvoice() {
        PaymentInvoice invoice = new PaymentInvoice();
        invoice.setPayload("payload-1");
        invoice.setTelegramChatId(123L);
        invoice.setAmount(10_000L);
        invoice.setCurrency("RUB");
        when(paymentInvoiceRepository.findByPayload("payload-1"))
                .thenReturn(java.util.Optional.of(invoice));

        assertThat(paymentService.validatePreCheckout("payload-1", 10_000, "RUB", 123L)).isTrue();
        assertThat(paymentService.validatePreCheckout("payload-1", 9_999, "RUB", 123L)).isFalse();
        assertThat(paymentService.validatePreCheckout("payload-1", 10_000, "XTR", 123L)).isFalse();
        assertThat(paymentService.validatePreCheckout("payload-1", 10_000, "RUB", 999L)).isFalse();
        assertThat(paymentService.validatePreCheckout("payload-1", 10_000, "RUB", null)).isFalse();
        assertThat(paymentService.validatePreCheckout("unknown", 10_000, "RUB", 123L)).isFalse();
    }

    /*
     * Старый счёт (старше 24 часов) не принимается: цена или условия могли
     * измениться, а payload — остаться тем же.
     */
    @Test
    void shouldRejectPrecheckout_whenInvoiceIsOlderThan24Hours() {
        when(paymentInvoiceRepository.findByPayload("payload-old"))
                .thenReturn(java.util.Optional.of(
                        invoice("payload-old", Instant.now().minus(Duration.ofHours(25)))));

        assertThat(paymentService.validatePreCheckout("payload-old", 10_000, "RUB", 123L)).isFalse();
    }

    /*
     * Свежий счёт (час назад) проходит проверку — граница в 24 часа не должна
     * отсекать нормальные платежи.
     */
    @Test
    void shouldAcceptPrecheckout_whenInvoiceIsFresh() {
        when(paymentInvoiceRepository.findByPayload("payload-fresh"))
                .thenReturn(java.util.Optional.of(
                        invoice("payload-fresh", Instant.now().minus(Duration.ofHours(1)))));

        assertThat(paymentService.validatePreCheckout("payload-fresh", 10_000, "RUB", 123L)).isTrue();
    }

    /*
     * Первый платёж: insertIfAbsent вернул 1 — счёт переводится в
     * PAID с условием «был CREATED». Условие в markPaid
     * защищает от гонки между двумя одинаковыми уведомлениями.
     */
    @Test
    void shouldMarkInvoicePaid_whenPaymentRegisteredFirstTime() {
        when(paymentRepository.insertIfAbsent(
                1L, "tg-charge", "provider-charge", "payload-1", 10_000L, "RUB"))
                .thenReturn(1);
        when(paymentInvoiceRepository.markPaid(
                any(), any(), any(), any())).thenReturn(1);

        assertThat(paymentService.registerPayment(
                1L, "tg-charge", "provider-charge", 10_000L, "RUB", "payload-1")).isTrue();

        verify(paymentInvoiceRepository).markPaid(
                eq("payload-1"),
                eq(PaymentInvoice.STATUS_PAID),
                eq(PaymentInvoice.STATUS_CREATED),
                any());
    }

    /*
     * Повторная доставка successful_payment: insertIfAbsent
     * вернул 0 — платёж уже учтён. Возвращаем false и не трогаем
     * статус счёта, иначе пользователь получил бы второе «спасибо».
     */
    @Test
    void shouldSkipMarkPaid_whenPaymentIsDuplicate() {
        when(paymentRepository.insertIfAbsent(
                1L, "tg-charge", "provider-charge", "payload-1", 10_000L, "RUB"))
                .thenReturn(0);

        assertThat(paymentService.registerPayment(
                1L, "tg-charge", "provider-charge", 10_000L, "RUB", "payload-1")).isFalse();

        verify(paymentInvoiceRepository, never()).markPaid(any(), any(), any(), any());
    }

    /*
     * Обработка строки очереди: сначала резолвится пользователь по chatId
     * (его может ещё не быть в БД), затем выполняется тот же
     * registerPayment, что и для прямого уведомления.
     */
    @Test
    void shouldProcessInboxPaymentThroughUserResolution() {
        PaymentInbox inbox = new PaymentInbox();
        inbox.setTelegramChatId(123L);
        inbox.setUsername("john");
        inbox.setTelegramChargeId("tg-charge");
        inbox.setProviderChargeId("provider-charge");
        inbox.setAmount(10_000L);
        inbox.setCurrency("RUB");
        inbox.setInvoicePayload("payload-1");

        when(userService.findOrCreate(123L, "john"))
                .thenReturn(new UserRef(1L, 123L, "Europe/Moscow", true));
        when(paymentRepository.insertIfAbsent(
                1L, "tg-charge", "provider-charge", "payload-1", 10_000L, "RUB"))
                .thenReturn(1);

        assertThat(paymentService.processPayment(inbox)).isTrue();

        verify(paymentInvoiceRepository).markPaid(
                eq("payload-1"), eq(PaymentInvoice.STATUS_PAID),
                eq(PaymentInvoice.STATUS_CREATED), any());
    }

    /*
     * Заглушка сохранения: присваивает счёту id, как это сделала бы БД.
     * Без id нельзя проверить вызов deleteById.
     */
    private void stubSavedInvoice() {
        when(paymentInvoiceRepository.save(any(PaymentInvoice.class)))
                .thenAnswer(invocation -> {
                    PaymentInvoice invoice = invocation.getArgument(0);
                    invoice.setId(42L);
                    return invoice;
                });
    }

    // Собирает сохранённый счёт с заданным payload и датой создания.
    private PaymentInvoice invoice(String payload, Instant createdAt) {
        PaymentInvoice invoice = new PaymentInvoice();
        invoice.setPayload(payload);
        invoice.setTelegramChatId(123L);
        invoice.setAmount(10_000L);
        invoice.setCurrency("RUB");
        invoice.setStatus(PaymentInvoice.STATUS_CREATED);
        invoice.setCreatedAt(createdAt);
        return invoice;
    }
}
