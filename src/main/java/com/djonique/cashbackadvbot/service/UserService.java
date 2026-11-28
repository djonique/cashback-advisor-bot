package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.domain.AppUser;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.exception.ValidationException;
import com.djonique.cashbackadvbot.repository.AppUserRepository;
import com.djonique.cashbackadvbot.util.LogUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final AppUserRepository appUserRepository;
    private final TimeZoneService timeZoneService;

    /*
     * Находит пользователя или создаёт его одним атомарным SQL-запросом.
     * Перехват DataIntegrityViolationException здесь недопустим: ошибка
     * constraint'а помечает текущую транзакцию rollback-only, и вызывающий
     * код (например, processPayment) падает на commit.
     *
     * Upsert заодно снимает telegram_blocked_at: любое обращение пользователя
     * означает, что бот больше не заблокирован.
     */
    @Transactional
    public UserRef findOrCreate(Long telegramChatId, String username) {
        AppUser user = appUserRepository.upsert(telegramChatId, username);
        log.debug("Пользователь найден или создан: id={}, chatId={}",
                user.getId(), LogUtils.maskChatId(telegramChatId));
        return new UserRef(user.getId(), user.getTelegramChatId(),
                user.getTimezone(), user.isNotificationsEnabled());
    }

    /*
     * Переключает ежемесячные напоминания и возвращает новое состояние.
     *
     * При включении «догоняем» текущий месяц: без этого первый же тик
     * планировщика прислал бы напоминание за месяц, в котором пользователь
     * был отписан. Следующее напоминание придёт 1-го числа в 00:05 по его зоне.
     */
    @Transactional
    public boolean toggleNotifications(Long userId) {
        AppUser user = requireUser(userId);
        boolean enabled = !user.isNotificationsEnabled();
        user.setNotificationsEnabled(enabled);
        if (enabled) {
            user.setLastNotifiedMonth(timeZoneService.currentMonth(userId));
        }
        log.info("Напоминания переключены: userId={}, enabled={}", userId, enabled);
        return enabled;
    }

    private AppUser requireUser(Long userId) {
        return appUserRepository.findById(userId)
                .orElseThrow(() -> new ValidationException("Пользователь не найден"));
    }
}
