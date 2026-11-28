package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.domain.AppUser;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private TimeZoneService timeZoneService;

    @InjectMocks
    private UserService userService;

    @Test
    void shouldResolveUserThroughAtomicUpsert() {
        when(appUserRepository.upsert(123L, "john"))
                .thenReturn(user(7L, 123L, "john"));

        UserRef ref = userService.findOrCreate(123L, "john");

        assertThat(ref).isEqualTo(new UserRef(7L, 123L, "Europe/Moscow", true));
        verify(appUserRepository).upsert(123L, "john");
    }

    /*
     * Регрессия на гонку: вставка и обновление username должны идти одним
     * upsert-запросом, без select + save + перехвата DataIntegrityViolation.
     */
    @Test
    void shouldNotReadOrSaveUserSeparately() {
        when(appUserRepository.upsert(123L, null))
                .thenReturn(user(7L, 123L, "john"));

        userService.findOrCreate(123L, null);

        verify(appUserRepository).upsert(123L, null);
        verify(appUserRepository, never()).save(any(AppUser.class));
        verify(appUserRepository, never()).findByTelegramChatId(any());
    }

    /*
     * Включение напоминаний не должно «догонять» текущий месяц: иначе первый
     * же тик планировщика прислал бы напоминание за месяц, который пользователь
     * только что провёл без уведомлений. Отметка ставится сразу.
     */
    @Test
    void shouldMarkCurrentMonth_whenNotificationsAreEnabled() {
        AppUser user = user(7L, 123L, "john");
        user.setNotificationsEnabled(false);
        when(appUserRepository.findById(7L)).thenReturn(Optional.of(user));
        when(timeZoneService.currentMonth(7L)).thenReturn("2026-11");

        boolean enabled = userService.toggleNotifications(7L);

        assertThat(enabled).isTrue();
        assertThat(user.isNotificationsEnabled()).isTrue();
        assertThat(user.getLastNotifiedMonth()).isEqualTo("2026-11");
    }

    @Test
    void shouldKeepLastNotifiedMonth_whenNotificationsAreDisabled() {
        AppUser user = user(7L, 123L, "john");
        user.setLastNotifiedMonth("2026-11");
        when(appUserRepository.findById(7L)).thenReturn(Optional.of(user));

        boolean enabled = userService.toggleNotifications(7L);

        assertThat(enabled).isFalse();
        assertThat(user.isNotificationsEnabled()).isFalse();
        // Отключение не должно терять уже отправленную отметку.
        assertThat(user.getLastNotifiedMonth()).isEqualTo("2026-11");
    }

    private AppUser user(Long id, Long chatId, String username) {
        AppUser user = new AppUser();
        user.setId(id);
        user.setTelegramChatId(chatId);
        user.setUsername(username);
        return user;
    }
}
