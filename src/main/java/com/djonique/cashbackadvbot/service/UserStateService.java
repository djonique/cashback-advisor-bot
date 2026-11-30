package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.bot.state.DialogState;
import com.djonique.cashbackadvbot.domain.UserState;
import com.djonique.cashbackadvbot.exception.ValidationException;
import com.djonique.cashbackadvbot.repository.UserStateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.Collection;
import java.util.Optional;
import java.util.function.UnaryOperator;

/*
 * Единая точка работы с FSM-состоянием диалога.
 *
 * Хендлеры не трогают user_state напрямую: они просят «поставь состояние»,
 * «прочитай контекст» или «измени контекст атомарно». Здесь же живёт вся
 * конкурентная защита — пессимистическая блокировка строки и @Version.
 *
 * Контекст — обычный Java-объект (обычно record), который сериализуется в JSONB.
 * Поэтому один и тот же сервис обслуживает и мастер настройки, и ввод суммы доната.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserStateService {

    private final UserStateRepository userStateRepository;
    private final ObjectMapper objectMapper;

    /*
     * Полностью заменяет состояние и контекст пользователя.
     *
     * Вызывается в начале сценария: например, при входе в мастер настройки или
     * при показе приглашения «введите сумму доната». Пара «state + context»
     * пишется одной транзакцией, поэтому промежуточного состояния, где новое
     * состояние уже стоит, а контекст ещё старый, не существует.
     *
     * Параметр userId: кому ставим состояние
     * Параметр state: новое состояние FSM
     * Параметр contextObject: произвольный объект-контекст; null — очистить контекст
     */
    @Transactional
    public void setState(Long userId, DialogState state, Object contextObject) {
        UserState userState = lockOrCreate(userId);

        userState.setState(state.name());
        userState.setContext(toJson(contextObject));

        userStateRepository.save(userState);
        log.debug("Состояние пользователя id={} сохранено: {}", userId, state);
    }

    /*
     * Текущее состояние диалога.
     *
     * Если строки нет, вернётся DialogState#IDLE: новый пользователь или
     * пользователь после очистки должен вести себя как обычный «просто пишу боту»,
     * а не как застрявший в середине мастера.
     *
     * Параметр userId: id пользователя
     * Возвращает: состояние или IDLE, если его нет
     */
    @Transactional(readOnly = true)
    public DialogState getState(Long userId) {
        return userStateRepository.findById(userId)
                .map(UserState::getState)
                .map(this::parseState)
                .orElse(DialogState.IDLE);
    }

    /*
     * Читает контекст диалога в нужный тип.
     *
     * Зачем параметр type: в JSONB лежит разный контекст для разных сценариев
     * (SelectionContext, DonationPromptContext). Тип знает вызывающий
     * хендлер, а сервис остаётся универсальным.
     *
     * Optional здесь означает «контекста нет», а битый JSON — это уже
     * ValidationException: данные испорчены, и продолжать сценарий нельзя.
     *
     * Параметр userId: id пользователя
     * Параметр type: класс, в который разобрать JSON
     */
    @Transactional(readOnly = true)
    public <T> Optional<T> getContext(Long userId, Class<T> type) {
        return userStateRepository.findById(userId)
                .map(UserState::getContext)
                .filter(json -> !json.isBlank())
                .map(json -> deserialize(userId, json, type));
    }

    /*
     * Атомарно читает и изменяет контекст в одной транзакции.
     * Благодаря этому @Version на user_state действительно защищает от потерянных обновлений.
     *
     * Почему лямбда, а не getContext + setState: между двумя вызовами мог бы
     * проскочить другой апдейт, и одно изменение затёрло бы другое. Здесь чтение
     * и запись идут под одной блокировкой строки.
     *
     * Пример: ввод процента берёт текущий SelectionContext, добавляет процент
     * и сдвигает очередь категорий. Всё это должно произойти над ОДНИМ снимком.
     *
     * Параметр userId: id пользователя
     * Параметр state: состояние, которое нужно выставить вместе с изменением
     * Параметр type: тип контекста для десериализации
     * Параметр mutator: функция «старый контекст -> новый контекст»
     * Возвращает: новый контекст (удобно сразу показать следующую категорию)
     */
    @Transactional
    public <T> T updateContext(Long userId,
                               DialogState state,
                               Class<T> type,
                               UnaryOperator<T> mutator) {
        UserState userState = lockOrCreate(userId);

        T current = userState.getContext() == null || userState.getContext().isBlank()
                ? null
                : deserialize(userId, userState.getContext(), type);
        T updated = mutator.apply(current);

        userState.setState(state.name());
        userState.setContext(toJson(updated));

        userStateRepository.save(userState);
        log.debug("Состояние пользователя id={} сохранено: {}", userId, state);
        return updated;
    }

    /*
     * Сбрасывает диалог пользователя в «чистое» состояние.
     *
     * Вызывается после успешного сохранения настроек, при устаревшей сессии
     * и при ошибках. Удаление строки, а не запись IDLE, выбрано намеренно:
     * не хранить мусор проще, чем следить за его актуальностью.
     *
     * Параметр userId: id пользователя
     */
    @Transactional
    public void clearState(Long userId) {
        userStateRepository.deleteByUserId(userId);
        log.debug("Состояние пользователя id={} очищено", userId);
    }

    /*
     * Сбрасывает состояния сразу у пачки пользователей.
     *
     * Нужно ежемесячной рассылке: перед напоминанием «выберите категории» старый
     * черновик мастера не должен пережить смену месяца. Пустая коллекция —
     * нормальный случай (некому слать), поэтому выходим без запроса в БД.
     *
     * Параметр userIds: кому очистить состояние
     */
    @Transactional
    public void clearStates(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        userStateRepository.deleteByUserIds(userIds);
        log.debug("Состояния {} пользователей очищены", userIds.size());
    }

    /*
     * Гарантирует, что строка состояния существует, и блокирует её до коммита.
     *
     * Два шага, и оба важны:
     *
     * - insertIfAbsent — INSERT ... ON CONFLICT DO NOTHING.
     *       Без него SELECT ... FOR UPDATE по несуществующей строке ничего
     *       не блокирует, и два первых сообщения пользователя одновременно
     *       попытались бы сделать INSERT — один упал бы на нарушении PK.
     * - findByIdForUpdate — уже реальная блокировка существующей строки.
     *
     * В результате апдейты одного пользователя выполняются строго по очереди,
     * а разные пользователи друг друга не ждут.
     */
    private UserState lockOrCreate(Long userId) {
        userStateRepository.insertIfAbsent(userId);
        return userStateRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new IllegalStateException(
                        "Не удалось создать user_state для userId=" + userId));
    }

    /*
     * Разбирает имя состояния, не роняя обработку update.
     *
     * Если в БД осталось состояние от старой версии кода (enum переименовали или
     * удалили), пользователь не должен получать 500 на каждое сообщение. Считаем
     * это «чистым листом» и продолжаем с IDLE.
     */
    private DialogState parseState(String state) {
        try {
            return DialogState.valueOf(state);
        } catch (IllegalArgumentException e) {
            log.warn("Неизвестное состояние '{}', сбрасываем в IDLE", state);
            return DialogState.IDLE;
        }
    }

    /*
     * Сериализует контекст в JSON для колонки jsonb.
     *
     * Ошибку не глотаем: если объект нельзя превратить в JSON, это ошибка
     * программиста, а не пользователя. Молчаливое null привело бы
     * к тому, что мастер «забыл» бы выбор, и пользователь застрял бы в цикле.
     */
    private String toJson(Object contextObject) {
        if (contextObject == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(contextObject);
        } catch (JacksonException e) {
            log.error("Не удалось сериализовать контекст диалога в JSON", e);
            throw new IllegalStateException("Ошибка сериализации контекста диалога", e);
        }
    }

    /*
     * Разбирает JSON из БД в объект контекста.
     *
     * В отличие от #parseState, здесь ошибка — это ValidationException:
     * без контекста продолжать мастер бессмысленно (неизвестно, какой банк и какие
     * категории выбраны). Пользователь получит «начните заново», а не пустой экран.
     */
    private <T> T deserialize(Long userId, String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (JacksonException e) {
            log.error("Не удалось разобрать контекст диалога userId={} в тип {}",
                    userId, type.getSimpleName(), e);
            throw new ValidationException("Контекст диалога повреждён, начните заново");
        }
    }
}
