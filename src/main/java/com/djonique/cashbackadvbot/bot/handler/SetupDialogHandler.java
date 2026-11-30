package com.djonique.cashbackadvbot.bot.handler;

import com.djonique.cashbackadvbot.bot.BotSender;
import com.djonique.cashbackadvbot.bot.keyboard.KeyboardFactory;
import com.djonique.cashbackadvbot.bot.state.DialogState;
import com.djonique.cashbackadvbot.domain.CashbackPercent;
import com.djonique.cashbackadvbot.dto.SelectionContext;
import com.djonique.cashbackadvbot.dto.SelectionInput;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.exception.ValidationException;
import com.djonique.cashbackadvbot.service.BankCatalogService;
import com.djonique.cashbackadvbot.service.SelectionService;
import com.djonique.cashbackadvbot.service.UserStateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.MaybeInaccessibleMessage;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;

import java.math.BigDecimal;
import java.util.*;

/*
 * Вторая половина мастера: пошаговый ввод процентов и сохранение настроек.
 *
 * Работает как очередь: pendingCategories содержит категории, для которых
 * процент ещё не введён. Каждое сообщение пользователя снимает первую категорию
 * из очереди, а когда очередь пуста — настройки сохраняются одним вызовом
 * SelectionService#replaceSelection.
 *
 * Такой порядок даёт две гарантии: проценты собираются в памяти и в БД попадают
 * только полным набором, а частично заполненная настройка не может «зависнуть»
 * в базе.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SetupDialogHandler {

    private static final String EMPTY_SELECTION_TEXT = "Вы ничего не выбрали";
    private static final String INVALID_PERCENT_TEXT = "Ошибка! Введите число от 0 до 100";
    private static final String SAVED_TEXT = "✅ Настройки сохранены!";
    private static final String STALE_SESSION_TEXT = "Сессия настройки устарела, начните заново";
    private static final String SAVE_ERROR_TEXT = "Не удалось сохранить настройки, начните заново";
    private static final String BANK_NOT_FOUND_TEXT = "Банк не найден, начните настройку заново";

    private final UserStateService userStateService;
    private final SelectionService selectionService;
    private final BankCatalogService bankCatalogService;
    private final KeyboardFactory keyboardFactory;
    private final BotSender botSender;

    /*
     * Запускает ввод процентов без привязки к сообщению.
     *
     * Удобная перегрузка для сценариев, где нет callback: следующий вопрос
     * будет отправлен новым сообщением.
     */
    public void startPercentInput(UserRef user, SelectionContext context) {
        startPercentInput(user, context, null);
    }

    /*
     * Готовит очередь категорий и задаёт первый вопрос о проценте.
     *
     * Пропускает сценарий, если ничего не выбрано или банк исчез из справочника:
     * сохранять настройки для несуществующего банка нельзя, это упало бы на
     * внешнем ключе. Очередь строится из выбранных категорий, проценты собираются
     * по мере ответов.
     */
    public void startPercentInput(UserRef user, SelectionContext context, CallbackQuery callbackQuery) {
        Set<Long> selectedCategoryIds = context.selectedCategoryIds();
        if (selectedCategoryIds == null || selectedCategoryIds.isEmpty()) {
            reply(user, callbackQuery, EMPTY_SELECTION_TEXT, keyboardFactory.getBackToMainKeyboard());
            return;
        }
        if (bankCatalogService.isBankMissing(context.bankId())) {
            log.warn("Банк из контекста не найден: bankId={}", context.bankId());
            userStateService.clearState(user.id());
            reply(user, callbackQuery, BANK_NOT_FOUND_TEXT, keyboardFactory.getMainMenuKeyboard(user));
            return;
        }

        SelectionContext updatedContext = new SelectionContext(
                context.bankId(),
                selectedCategoryIds,
                new HashMap<>(),
                new ArrayList<>(selectedCategoryIds));

        userStateService.setState(user.id(), DialogState.ENTERING_PERCENT, updatedContext);
        log.info("Начат ввод процентов: userId={}, категорий={}",
                user.id(), updatedContext.pendingCategories().size());
        askNextCategory(user, updatedContext, callbackQuery);
    }

    /*
     * Принимает введённый процент и переходит к следующей категории.
     *
     * Процент разбирается через CashbackPercent#parse: допускаются и
     * точка, и запятая, но не «abc» и не значения вне 0–100. При ошибке
     * состояние не меняется, поэтому пользователь может просто повторить ввод.
     */
    public void handlePercentInput(UserRef user, String input) {
        BigDecimal percent = CashbackPercent.parse(input).orElse(null);
        if (percent == null) {
            botSender.send(user.telegramChatId(), INVALID_PERCENT_TEXT, null);
            return;
        }

        SelectionContext updatedContext;
        try {
            updatedContext = userStateService.updateContext(
                    user.id(),
                    DialogState.ENTERING_PERCENT,
                    SelectionContext.class,
                    current -> applyPercent(current, percent));
        } catch (ValidationException e) {
            log.warn("Ввод процента без активного контекста: userId={}", user.id());
            userStateService.clearState(user.id());
            botSender.send(user.telegramChatId(), STALE_SESSION_TEXT,
                    keyboardFactory.getMainMenuKeyboard(user));
            return;
        }

        log.debug("Введён процент: userId={}, percent={}", user.id(), percent);
        askNextCategory(user, updatedContext);
    }

    // Перегрузка без callback: следующий вопрос отправляется новым сообщением.
    private void askNextCategory(UserRef user, SelectionContext context) {
        askNextCategory(user, context, null);
    }

    /*
     * Задаёт вопрос о проценте для первой категории в очереди.
     *
     * Если категория исчезла из справочника (например, её убрали миграцией),
     * она пропускается, а не роняет весь мастер. Когда очередь пуста —
     * переходим к сохранению.
     */
    private void askNextCategory(UserRef user, SelectionContext context, CallbackQuery callbackQuery) {
        List<Long> pendingCategories = context.pendingCategories();
        if (pendingCategories == null || pendingCategories.isEmpty()) {
            finishSetup(user, context);
            return;
        }

        Long categoryId = pendingCategories.getFirst();
        String categoryName = bankCatalogService.findLocalCategoryName(context.bankId(), categoryId).orElse(null);

        if (categoryName == null) {
            log.warn("Категория из контекста не найдена: categoryId={}, пропускаем", categoryId);
            List<Long> remaining = new ArrayList<>(pendingCategories);
            remaining.removeFirst();
            SelectionContext updatedContext = new SelectionContext(
                    context.bankId(),
                    context.selectedCategoryIds(),
                    context.percents(),
                    remaining);
            userStateService.setState(user.id(), DialogState.ENTERING_PERCENT, updatedContext);
            askNextCategory(user, updatedContext, callbackQuery);
            return;
        }

        String text = "Введите процент кешбэка для категории «" + categoryName + "» (например, 5 или 7.5):";
        reply(user, callbackQuery, text, null);
    }

    /*
     * Показывает текст, по возможности редактируя сообщение под кнопкой.
     *
     * Ввод процентов идёт вперемешку с callback'ами и текстом, поэтому нужен
     * гибкий способ: обновить существующее сообщение или отправить новое.
     */
    private void reply(UserRef user,
                       CallbackQuery callbackQuery,
                       String text,
                       InlineKeyboardMarkup keyboard) {
        if (callbackQuery != null && callbackQuery.getMessage() != null) {
            MaybeInaccessibleMessage message = callbackQuery.getMessage();
            if (botSender.editMessageText(message.getChatId(), message.getMessageId(), text, keyboard)) {
                return;
            }
        }
        botSender.send(user.telegramChatId(), text, keyboard);
    }

    /*
     * Сохраняет настройки одним вызовом сервиса.
     *
     * Сначала проверяет, что проценты собраны для всех выбранных категорий:
     * частичный набор в БД был бы хуже, чем просьба начать заново.
     * replaceSelection заменяет выборы банка атомарно — старые категории
     * не остаются «висеть» рядом с новыми.
     */
    private void finishSetup(UserRef user, SelectionContext context) {
        if (context.bankId() == null) {
            log.warn("Завершение настройки без банка: userId={}", user.id());
            userStateService.clearState(user.id());
            botSender.send(user.telegramChatId(), STALE_SESSION_TEXT,
                    keyboardFactory.getMainMenuKeyboard(user));
            return;
        }

        Map<Long, BigDecimal> percents = context.percents() == null ? Map.of() : context.percents();
        Set<Long> selectedCategoryIds = context.selectedCategoryIds() == null
                ? Set.of()
                : context.selectedCategoryIds();
        List<SelectionInput> inputs = selectedCategoryIds.stream()
                .filter(percents::containsKey)
                .map(categoryId -> new SelectionInput(categoryId, percents.get(categoryId)))
                .toList();

        if (inputs.size() != selectedCategoryIds.size()) {
            log.warn("Не удалось собрать проценты для всех категорий: userId={}, выбрано={}, собрано={}",
                    user.id(), selectedCategoryIds.size(), inputs.size());
            userStateService.clearState(user.id());
            botSender.send(user.telegramChatId(), SAVE_ERROR_TEXT,
                    keyboardFactory.getMainMenuKeyboard(user));
            return;
        }

        try {
            selectionService.replaceSelection(user.id(), context.bankId(), inputs);
        } catch (ValidationException e) {
            log.warn("Некорректная настройка: userId={}, причина={}", user.id(), e.getMessage());
            userStateService.clearState(user.id());
            botSender.send(user.telegramChatId(), "Ошибка: " + e.getMessage(),
                    keyboardFactory.getMainMenuKeyboard(user));
            return;
        } catch (DataIntegrityViolationException e) {
            log.warn("Конфликт при сохранении настроек: userId={}, bankId={}",
                    user.id(), context.bankId(), e);
            userStateService.clearState(user.id());
            botSender.send(user.telegramChatId(),
                    "Настройки изменились в другом сообщении, начните заново",
                    keyboardFactory.getMainMenuKeyboard(user));
            return;
        }

        userStateService.clearState(user.id());

        log.info("Настройки сохранены: userId={}, bankId={}, категорий={}",
                user.id(), context.bankId(), inputs.size());
        botSender.send(user.telegramChatId(), SAVED_TEXT, keyboardFactory.getMainMenuKeyboard(user));
    }

    /*
     * Возвращает новый контекст с записанным процентом и укороченной очередью.
     *
     * Функция чистая: не мутирует исходный контекст, а копирует коллекции. Так
     * updateContext может безопасно сравнить результат и сохранить его
     * в рамках одной транзакции.
     */
    private SelectionContext applyPercent(SelectionContext current, BigDecimal percent) {
        if (current == null
                || current.pendingCategories() == null
                || current.pendingCategories().isEmpty()) {
            throw new ValidationException(STALE_SESSION_TEXT);
        }

        Long categoryId = current.pendingCategories().getFirst();

        Map<Long, BigDecimal> percents = current.percents() == null
                ? new HashMap<>()
                : new HashMap<>(current.percents());
        percents.put(categoryId, percent);

        List<Long> pendingCategories = new ArrayList<>(current.pendingCategories());
        pendingCategories.removeFirst();

        return new SelectionContext(
                current.bankId(),
                current.selectedCategoryIds(),
                percents,
                pendingCategories);
    }
}
