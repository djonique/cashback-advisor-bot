package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.bot.BotSender;
import com.djonique.cashbackadvbot.bot.SendOutcome;
import com.djonique.cashbackadvbot.bot.keyboard.KeyboardFactory;
import com.djonique.cashbackadvbot.domain.AppUser;
import com.djonique.cashbackadvbot.repository.AppUserRepository;
import com.djonique.cashbackadvbot.repository.UserBankSelectionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/*
 * Тесты MonthlyNotificationService: рассылка напоминаний по зонам.
 *
 * Проверяются три решения, которые легко сломать при рефакторинге:
 *
 * - сбой одного пользователя не прерывает рассылку остальным;
 * - 403 означает блокировку бота, а не «уведомлён» — такого пользователя
 *       нельзя терять навсегда;
 * - до 00:05 по местному времени зона не рассылается, иначе жители
 *       востока получат напоминание за предыдущий месяц.
 */
@ExtendWith(MockitoExtension.class)
class MonthlyNotificationServiceTest {

    private static final String ZONE = "Europe/Moscow";
    private static final String MONTH = "2026-11";

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private UserBankSelectionRepository userBankSelectionRepository;

    @Mock
    private BotSender botSender;

    @Mock
    private UserStateService userStateService;

    @Mock
    private KeyboardFactory keyboardFactory;

    @Mock
    private TimeZoneService timeZoneService;

    @Mock
    private Clock clock;

    @InjectMocks
    private MonthlyNotificationService service;

    /*
     * Ошибка Telegram у первого пользователя не должна останавливать рассылку.
     * Отметка «уведомлён» ставится только тому, кому сообщение реально ушло.
     */
    @Test
    void shouldContinueSendingAndMarkNotified_whenOneUserFails() {
        AppUser broken = user(1L, 555L);
        AppUser healthy = user(2L, 666L);
        when(appUserRepository.findUsersToNotify(
                eq(ZONE), eq(MONTH), anyLong(), any(Pageable.class)))
                .thenReturn(List.of(broken, healthy))
                .thenReturn(List.of());
        when(timeZoneService.monthName(MONTH)).thenReturn("ноябрь");
        when(keyboardFactory.getMonthlyNotificationKeyboard())
                .thenReturn(new InlineKeyboardMarkup());
        when(botSender.sendOutcome(eq(555L), anyString(), any()))
                .thenThrow(new RuntimeException("telegram timeout"));
        when(botSender.sendOutcome(eq(666L), anyString(), any()))
                .thenReturn(SendOutcome.SENT);

        service.broadcastZone(ZONE, MONTH);

        // Ошибка первого пользователя не должна прервать рассылку второму.
        verify(botSender).sendOutcome(eq(666L), anyString(), any());
        verify(userStateService).clearStates(List.of(1L, 2L));

        // Отметка ставится только тому, кому сообщение реально ушло.
        verify(appUserRepository).markNotified(2L, MONTH);
        verify(appUserRepository, never()).markNotified(1L, MONTH);
    }

    /*
     * 403 означает, что пользователь заблокировал бота. Такому не ставим
     * last_notified_month: отметка «уведомлён» скрыла бы его навсегда,
     * а блокировка снимается при следующем обращении к боту.
     */
    @Test
    void shouldMarkBlocked_whenTelegramReturns403() {
        AppUser blocked = user(1L, 555L);
        when(appUserRepository.findUsersToNotify(
                eq(ZONE), eq(MONTH), anyLong(), any(Pageable.class)))
                .thenReturn(List.of(blocked))
                .thenReturn(List.of());
        when(timeZoneService.monthName(MONTH)).thenReturn("ноябрь");
        when(keyboardFactory.getMonthlyNotificationKeyboard())
                .thenReturn(new InlineKeyboardMarkup());
        when(botSender.sendOutcome(eq(555L), anyString(), any()))
                .thenReturn(SendOutcome.BLOCKED);
        when(clock.instant()).thenReturn(Instant.parse("2026-11-30T21:10:00Z"));

        service.broadcastZone(ZONE, MONTH);

        verify(appUserRepository).markBlocked(
                1L, Instant.parse("2026-11-30T21:10:00Z"));
        verify(appUserRepository, never()).markNotified(anyLong(), anyString());
        assertThat(blocked.getLastNotifiedMonth()).isNull();
    }

    /*
     * Планировщик тикает каждые 5 минут, но до 00:05 по зоне пользователя
     * слать нечего: иначе Владивосток получил бы напоминание за предыдущий
     * месяц за 7 часов до своей полуночи.
     */
    @Test
    void shouldSkipZone_whenLocalTimeIsBeforeNotificationTime() {
        ZoneId zone = ZoneId.of(ZONE);
        when(timeZoneService.activeZoneIds()).thenReturn(List.of(ZONE));
        when(timeZoneService.resolve(ZONE)).thenReturn(zone);
        // 23:00 по Москве 30 ноября — новый месяц ещё не наступил.
        when(clock.withZone(zone)).thenReturn(fixedClock("2026-11-30T20:00:00Z", zone));

        service.broadcastDueZones();

        verify(appUserRepository, never()).findUsersToNotify(
                anyString(), anyString(), anyLong(), any(Pageable.class));
    }

    /*
     * После 00:05 по местному времени зона рассылается за новый месяц.
     * Месяц вычисляется в зоне пользователя, а не в зоне JVM.
     */
    @Test
    void shouldBroadcastDueZone_whenLocalTimeIsPastNotificationTime() {
        ZoneId zone = ZoneId.of(ZONE);
        when(timeZoneService.activeZoneIds()).thenReturn(List.of(ZONE));
        when(timeZoneService.resolve(ZONE)).thenReturn(zone);
        // 00:10 1 декабря по Москве: напоминание уже пора отправлять.
        when(clock.withZone(zone)).thenReturn(fixedClock("2026-11-30T21:10:00Z", zone));
        when(timeZoneService.currentMonth(zone)).thenReturn("2026-12");
        when(timeZoneService.monthName("2026-12")).thenReturn("декабрь");
        when(appUserRepository.findUsersToNotify(
                eq(ZONE), eq("2026-12"), anyLong(), any(Pageable.class)))
                .thenReturn(List.of());

        service.broadcastDueZones();

        verify(appUserRepository).findUsersToNotify(
                eq(ZONE), eq("2026-12"), anyLong(), any(Pageable.class));
    }

    // Часы, зафиксированные на конкретном моменте и зоне.
    private Clock fixedClock(String instant, ZoneId zone) {
        return Clock.fixed(Instant.parse(instant), zone);
    }

    // Собирает пользователя с id и chatId.
    private AppUser user(Long id, Long chatId) {
        AppUser user = new AppUser();
        user.setId(id);
        user.setTelegramChatId(chatId);
        return user;
    }
}
