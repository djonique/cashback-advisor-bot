package com.djonique.cashbackadvbot.bot.handler;

import com.djonique.cashbackadvbot.bot.BotSender;
import com.djonique.cashbackadvbot.bot.keyboard.KeyboardFactory;
import com.djonique.cashbackadvbot.bot.state.DialogState;
import com.djonique.cashbackadvbot.dto.RecommendationDto;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.service.CashbackAdvisorService;
import com.djonique.cashbackadvbot.service.UserStateService;
import com.djonique.cashbackadvbot.util.TextLimiter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/*
 * Тесты CardHandler: валидация ввода и оформление ответа.
 *
 * Сам подбор карт здесь не проверяется — он в CashbackAdvisorServiceTest.
 * Хендлер отвечает за то, что видит пользователь: понятную ошибку для кривого
 * MCC, сообщение «ничего не найдено» и текст, который влезает в лимит Telegram.
 */
@ExtendWith(MockitoExtension.class)
class CardHandlerTest {

    @Mock
    private CashbackAdvisorService cashbackAdvisorService;

    @Mock
    private UserStateService userStateService;

    @Mock
    private BotSender botSender;

    @Mock
    private KeyboardFactory keyboardFactory;

    @InjectMocks
    private CardHandler handler;

    /*
     * «12» — это цифры, но не MCC. Запрос не должен уходить в сервис:
     * иначе пользователь получил бы «ничего не найдено» вместо подсказки.
     */
    @Test
    void shouldRejectInvalidMcc_withoutCallingAdvisor() {
        UserRef user = user();

        handler.handleInput(user, "12", DialogState.AWAITING_CARD_QUERY);

        verify(cashbackAdvisorService, never()).recommend(any(), anyString());
        verify(botSender).send(eq(user.telegramChatId()),
                eq("Ошибка: MCC-код должен состоять из 4 цифр. Попробуйте еще раз."), any());
    }

    /*
     * Слишком длинный код — та же ошибка. Проверка не зависит от состояния:
     * четыре цифры — единственный допустимый формат MCC.
     */
    @Test
    void shouldRejectDigitsOfWrongLength_inAnyState() {
        UserRef user = user();

        handler.handleInput(user, "12345", DialogState.AWAITING_CARD_QUERY);

        verify(cashbackAdvisorService, never()).recommend(any(), anyString());
        verify(botSender).send(eq(user.telegramChatId()),
                eq("Ошибка: MCC-код должен состоять из 4 цифр. Попробуйте еще раз."), any());
    }

    /*
     * Пустой результат — это не ошибка, а нормальный ответ. Состояние при этом
     * сбрасывается: запрос обработан, ждать от пользователя больше нечего.
     */
    @Test
    void shouldClearStateAndReportNotFound_whenNoRecommendations() {
        UserRef user = user();
        when(cashbackAdvisorService.recommend(1L, "Пятёрочка")).thenReturn(List.of());

        handler.handleInput(user, "Пятёрочка", DialogState.AWAITING_CARD_QUERY);

        verify(userStateService).clearState(1L);
        verify(botSender).send(eq(user.telegramChatId()),
                eq("Я не нашел карт, подходящих под ваш запрос."), any());
    }

    /*
     * Проверяет и медали, и формат процента: 5.00 должно стать «5»,
     * а не «5.00», иначе ответ выглядит небрежно.
     */
    @Test
    void shouldFormatRecommendations_withMedalsAndPercents() {
        UserRef user = user();
        when(cashbackAdvisorService.recommend(1L, "5411")).thenReturn(List.of(
                new RecommendationDto("Bank1", "Супермаркеты", new BigDecimal("5.00")),
                new RecommendationDto("Bank2", "Продукты", new BigDecimal("3"))));

        handler.handleInput(user, "5411", DialogState.AWAITING_CARD_QUERY);

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(botSender).send(any(), text.capture(), any());
        assertThat(text.getValue())
                .contains("🥇 Bank1 — 5% (Супермаркеты)")
                .contains("🥈 Bank2 — 3% (Продукты)");
    }

    /*
     * Регрессия на лимит Telegram: 500 рекомендаций гарантированно превышают
     * 4096 символов, но отправлять «сырой» текст нельзя — Telegram ответит 400.
     */
    @Test
    void shouldTruncateLongRecommendationsText_toTelegramLimit() {
        UserRef user = user();
        List<RecommendationDto> many = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            many.add(new RecommendationDto("Bank" + i,
                    "Очень длинное название категории " + i, new BigDecimal("5")));
        }
        when(cashbackAdvisorService.recommend(1L, "5411")).thenReturn(many);

        handler.handleInput(user, "5411", DialogState.AWAITING_CARD_QUERY);

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(botSender).send(any(), text.capture(), any());
        assertThat(text.getValue().length()).isLessThanOrEqualTo(TextLimiter.TELEGRAM_MAX_LENGTH);
    }

    // Тестовый пользователь с минимальным набором полей.
    private UserRef user() {
        return new UserRef(1L, 100L, "Europe/Moscow", false);
    }
}
