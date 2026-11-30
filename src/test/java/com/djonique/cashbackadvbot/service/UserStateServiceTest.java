package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.bot.state.DialogState;
import com.djonique.cashbackadvbot.domain.UserState;
import com.djonique.cashbackadvbot.dto.SelectionContext;
import com.djonique.cashbackadvbot.repository.UserStateRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/*
 * Тесты UserStateService: FSM-состояние и контекст диалога в БД.
 *
 * Здесь проверяются три вещи, от которых зависит весь мастер настройки:
 *
 * - отсутствие строки или неизвестное значение трактуются как IDLE;
 * - строка состояния создаётся до блокирующего чтения, иначе блокировать нечего;
 * - контекст обновляется в одной транзакции — без гонок между чтением и записью.
 */
@ExtendWith(MockitoExtension.class)
class UserStateServiceTest {

    @Mock
    private UserStateRepository userStateRepository;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private UserStateService userStateService;

    /*
     * Нет строки — значит пользователь не в сценарии. Возвращать null
     * было бы опасно: каждый вызов пришлось бы оборачивать проверкой.
     */
    @Test
    void shouldReturnIdle_whenStateDoesNotExist() {
        when(userStateRepository.findById(1L)).thenReturn(Optional.empty());

        assertThat(userStateService.getState(1L)).isEqualTo(DialogState.IDLE);
    }

    /*
     * В БД может оказаться значение, которого нет в enum (откат версии,
     * ручная правка). Это не повод падать: трактуем как IDLE.
     */
    @Test
    void shouldReturnIdle_whenStateIsUnknown() {
        UserState state = new UserState();
        state.setState("UNKNOWN");
        when(userStateRepository.findById(1L)).thenReturn(Optional.of(state));

        assertThat(userStateService.getState(1L)).isEqualTo(DialogState.IDLE);
    }

    // Сброс диалога — один DELETE по пользователю, без чтения строки.
    @Test
    void shouldDeleteStateByUserId() {
        userStateService.clearState(1L);

        verify(userStateRepository).deleteByUserId(1L);
    }

    /*
     * updateContext должен прочитать строку с блокировкой, применить
     * переданную функцию и сохранить и новое состояние, и новый JSON-контекст.
     */
    @Test
    void shouldUpdateContextInSingleTransaction() {
        UserState state = new UserState();
        state.setState(DialogState.IDLE.name());

        when(userStateRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(state));
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"bankId\":2}");

        SelectionContext result = userStateService.updateContext(
                1L,
                DialogState.CHOOSING_BANK,
                SelectionContext.class,
                current -> new SelectionContext(2L, Set.of(10L), Map.of(), List.of()));

        assertThat(result.bankId()).isEqualTo(2L);
        assertThat(state.getState()).isEqualTo(DialogState.CHOOSING_BANK.name());
        assertThat(state.getContext()).isEqualTo("{\"bankId\":2}");
        verify(userStateRepository).insertIfAbsent(1L);
        verify(userStateRepository).save(state);
    }

    /*
     * Порядок принципиален: insertIfAbsent выполняется до
     * findByIdForUpdate. Если сначала читать, у нового пользователя
     * нечего блокировать, и два параллельных update создали бы две строки.
     */
    @Test
    void shouldInsertStateRowBeforeLock_whenStateDoesNotExist() {
        UserState state = new UserState();
        state.setState(DialogState.IDLE.name());
        when(userStateRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(state));

        userStateService.setState(1L, DialogState.CHOOSING_BANK, null);

        InOrder order = inOrder(userStateRepository);
        order.verify(userStateRepository).insertIfAbsent(1L);
        order.verify(userStateRepository).findByIdForUpdate(1L);
        verify(userStateRepository).save(state);
    }

    /*
     * Если после вставки строки всё равно нет, это ошибка схемы/БД. Падаем
     * сразу с понятным сообщением, а не получаем NullPointerException
     * где-то ниже.
     */
    @Test
    void shouldFailFast_whenStateRowStillMissingAfterInsert() {
        when(userStateRepository.findByIdForUpdate(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userStateService.setState(1L, DialogState.IDLE, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("user_state");

        verify(userStateRepository).insertIfAbsent(1L);
    }
}
