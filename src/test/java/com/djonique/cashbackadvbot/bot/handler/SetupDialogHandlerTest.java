package com.djonique.cashbackadvbot.bot.handler;

import com.djonique.cashbackadvbot.bot.BotSender;
import com.djonique.cashbackadvbot.bot.keyboard.KeyboardFactory;
import com.djonique.cashbackadvbot.bot.state.DialogState;
import com.djonique.cashbackadvbot.dto.SelectionContext;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.service.BankCatalogService;
import com.djonique.cashbackadvbot.service.SelectionService;
import com.djonique.cashbackadvbot.service.UserStateService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/*
 * Тесты SetupDialogHandler: очередь ввода процентов и сохранение.
 *
 * Главная идея, которую защищают эти тесты: в БД попадает только полный набор
 * процентов. Если хотя бы одна категория осталась без процента, сохранения нет —
 * лучше попросить начать заново, чем записать половину.
 */
@ExtendWith(MockitoExtension.class)
class SetupDialogHandlerTest {

    @Mock
    private UserStateService userStateService;

    @Mock
    private SelectionService selectionService;

    @Mock
    private BankCatalogService bankCatalogService;

    @Mock
    private BotSender botSender;

    @Mock
    private KeyboardFactory keyboardFactory;

    @InjectMocks
    private SetupDialogHandler handler;

    /*
     * Первый вопрос должен содержать локальное название категории банка
     * («Продукты»), а не общее имя справочника.
     */
    @Test
    void shouldAskPercentWithLocalCategoryName() {
        UserRef user = user();
        SelectionContext context = new SelectionContext(
                1L,
                Set.of(10L),
                Map.of(),
                List.of(10L));
        when(bankCatalogService.findLocalCategoryName(1L, 10L)).thenReturn(Optional.of("Продукты"));

        handler.startPercentInput(user, context);

        verify(botSender).send(eq(user.telegramChatId()),
                eq("Введите процент кешбэка для категории «Продукты» (например, 5 или 7.5):"),
                isNull());
    }

    /*
     * Выбраны две категории, а процент есть только для одной — сохранение
     * запрещено. Иначе в БД осталась бы категория без процента, и рекомендации
     * по ней были бы бессмысленны.
     */
    @Test
    void shouldNotSave_whenSomeSelectedCategoriesHaveNoPercent() {
        UserRef user = user();
        SelectionContext context = new SelectionContext(
                1L,
                Set.of(10L, 20L),
                Map.of(10L, new BigDecimal("5")),
                List.of(10L));
        stubUpdateContext(user, context);

        handler.handlePercentInput(user, "6");

        verify(selectionService, never()).replaceSelection(anyLong(), anyLong(), any());
        verify(userStateService).clearState(1L);
        verify(botSender).send(eq(user.telegramChatId()),
                eq("Не удалось сохранить настройки, начните заново"), any());
    }

    /*
     * Параллельное сохранение из другого сообщения может нарушить уникальность
     * (пользователь + банк + месяц). Ловим DataIntegrityViolationException
     * и просим начать заново вместо показа «внутренней ошибки».
     */
    @Test
    void shouldReportConflict_whenConcurrentInsertFails() {
        UserRef user = user();
        SelectionContext context = new SelectionContext(
                1L,
                Set.of(10L),
                Map.of(),
                List.of(10L));
        stubUpdateContext(user, context);

        doThrow(new DataIntegrityViolationException("conflict"))
                .when(selectionService).replaceSelection(eq(1L), eq(1L), any());

        handler.handlePercentInput(user, "5");

        verify(userStateService).clearState(1L);
        verify(botSender).send(eq(user.telegramChatId()),
                eq("Настройки изменились в другом сообщении, начните заново"), any());
    }

    /*
     * Нажали «Готово», ничего не отметив. Проценты спрашивать не для чего,
     * поэтому сразу сообщаем об этом и не трогаем состояние.
     */
    @Test
    void shouldNotAskPercent_whenNothingSelected() {
        UserRef user = user();
        SelectionContext context = new SelectionContext(1L, Set.of(), Map.of(), List.of());

        handler.startPercentInput(user, context);

        verify(userStateService, never()).setState(any(), any(), any());
        verify(botSender).send(eq(user.telegramChatId()),
                eq("Вы ничего не выбрали"), any());
    }

    /*
     * Последний процент введён — очередь опустела, можно сохранять.
     * Проверяется и вызов сервиса, и сброс состояния, и финальное сообщение.
     */
    @Test
    void shouldSaveSelection_whenAllPercentsCollected() {
        UserRef user = user();
        SelectionContext context = new SelectionContext(
                1L,
                Set.of(10L),
                Map.of(),
                List.of(10L));
        stubUpdateContext(user, context);

        handler.handlePercentInput(user, "5");

        verify(selectionService).replaceSelection(eq(1L), eq(1L), any());
        verify(userStateService).clearState(1L);
        verify(botSender).send(eq(user.telegramChatId()),
                eq("✅ Настройки сохранены!"), any());
    }

    /*
     * Имитирует updateContext: берёт переданную функцию и применяет её
     * к подготовленному контексту. Так тест проверяет реальную логику
     * applyPercent, не поднимая БД.
     */
    private void stubUpdateContext(UserRef user, SelectionContext context) {
        when(userStateService.updateContext(eq(user.id()), eq(DialogState.ENTERING_PERCENT),
                eq(SelectionContext.class), any()))
                .thenAnswer(invocation -> {
                    UnaryOperator<SelectionContext> mutator = invocation.getArgument(3);
                    return mutator.apply(context);
                });
    }

    // Тестовый пользователь с минимальным набором полей.
    private UserRef user() {
        return new UserRef(1L, 100L, "Europe/Moscow", false);
    }
}
