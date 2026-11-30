package com.djonique.cashbackadvbot.bot.handler;

import com.djonique.cashbackadvbot.bot.BotSender;
import com.djonique.cashbackadvbot.bot.keyboard.KeyboardFactory;
import com.djonique.cashbackadvbot.bot.state.DialogState;
import com.djonique.cashbackadvbot.domain.MccCode;
import com.djonique.cashbackadvbot.dto.RecommendationDto;
import com.djonique.cashbackadvbot.dto.UserRef;
import com.djonique.cashbackadvbot.service.CashbackAdvisorService;
import com.djonique.cashbackadvbot.service.UserStateService;
import com.djonique.cashbackadvbot.util.LogUtils;
import com.djonique.cashbackadvbot.util.TextLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/*
 * Ответ на поисковый запрос пользователя: «какой картой выгоднее платить».
 *
 * Хендлер не содержит логики подбора — она в CashbackAdvisorService.
 * Его задача: отличить кривой MCC от обычного текста, вызвать сервис и красиво
 * уложить результат в лимит Telegram (4096 символов).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CardHandler {

    private static final String INVALID_MCC_TEXT =
            "Ошибка: MCC-код должен состоять из 4 цифр. Попробуйте еще раз.";
    private static final String NOT_FOUND_TEXT =
            "Я не нашел карт, подходящих под ваш запрос.";
    private static final String[] MEDALS = {"🥇", "🥈", "🥉"};
    private static final int MAX_INPUT_DISPLAY_LENGTH = 100;

    private final CashbackAdvisorService cashbackAdvisorService;
    private final UserStateService userStateService;
    private final KeyboardFactory keyboardFactory;
    private final BotSender botSender;

    /*
     * Обрабатывает ввод из чата как поисковый запрос.
     *
     * Отдельная проверка «только цифры, но не 4 знака» ловит опечатку в MCC
     * (например, «541» или «54112») и сразу просит исправить, вместо того чтобы
     * искать это как название магазина и отвечать «ничего не найдено».
     *
     * После успешного поиска состояние сбрасывается: запрос обработан, ждать
     * от пользователя больше нечего.
     *
     * Параметр user: автор запроса
     * Параметр input: текст сообщения
     * Параметр state: текущее состояние (в IDLE сбрасывать нечего)
     */
    public void handleInput(UserRef user, String input, DialogState state) {
        String trimmedInput = input == null ? "" : input.trim();
        // Набор из одних цифр — это попытка ввести MCC, а не магазин или категория.
        if (trimmedInput.matches("\\d+") && !MccCode.isValid(trimmedInput)) {
            botSender.send(user.telegramChatId(), INVALID_MCC_TEXT,
                    keyboardFactory.getBackToMainKeyboard());
            return;
        }

        List<RecommendationDto> recommendations =
                cashbackAdvisorService.recommend(user.id(), trimmedInput);
        if (state != DialogState.IDLE) {
            userStateService.clearState(user.id());
        }

        if (recommendations.isEmpty()) {
            log.info("Ничего не найдено: userId={}, inputLength={}",
                    user.id(), trimmedInput.length());
            botSender.send(user.telegramChatId(), NOT_FOUND_TEXT,
                    keyboardFactory.getMainMenuKeyboard(user));
            return;
        }

        log.info("Найдено рекомендаций: {} для userId={}",
                recommendations.size(), user.id());
        String text = buildRecommendationsText(trimmedInput, recommendations);
        if (!botSender.send(user.telegramChatId(), text,
                keyboardFactory.getMainMenuKeyboard(user))) {
            log.warn("Не удалось отправить рекомендации chatId={}",
                    LogUtils.maskChatId(user.telegramChatId()));
        }
    }

    /*
     * Собирает текст ответа со списком карт.
     *
     * Две защиты от лимитов Telegram:
     *
     * - ввод обрезается до 100 символов — иначе пользователь может прислать
     *       «название» на несколько тысяч знаков и раздуть ответ;
     * - строки добавляются, пока влезают в 4096 символов; если очередная
     *       не влезла — ставим многоточие, а не рвём сообщение на середине.
     */
    private String buildRecommendationsText(String input, List<RecommendationDto> recommendations) {
        String safeInput = input.length() <= MAX_INPUT_DISPLAY_LENGTH
                ? input
                : input.substring(0, MAX_INPUT_DISPLAY_LENGTH - 1) + "…";
        StringBuilder text = new StringBuilder()
                .append("Лучшие карты для «").append(safeInput).append("»:\n\n");

        for (int index = 0; index < recommendations.size(); index++) {
            RecommendationDto recommendation = recommendations.get(index);
            String line = medal(index) + " "
                    + recommendation.bankName() + " — "
                    + formatPercent(recommendation.percent()) + "% ("
                    + recommendation.categoryName() + ")\n";
            if (text.length() + line.length() > TextLimiter.TELEGRAM_MAX_LENGTH) {
                if (text.length() < TextLimiter.TELEGRAM_MAX_LENGTH) {
                    text.append('…');
                }
                break;
            }
            text.append(line);
        }
        return TextLimiter.truncate(text.toString().stripTrailing());
    }

    /*
     * Значок для места в списке.
     *
     * Первые три места получают медали, остальные — обычный номер. Так ответ
     * остаётся читаемым, даже если у пользователя много подходящих карт.
     */
    private String medal(int index) {
        return index < MEDALS.length ? MEDALS[index] : (index + 1) + ".";
    }

    /*
     * Печатает процент без лишних нулей: 5.00 -> "5", 7.50 -> "7.5".
     *
     * BigDecimal#stripTrailingZeros() без toPlainString() мог бы
     * выдать 5E+1, поэтому используем именно toPlainString().
     * null показываем как «?»: лучше честный вопрос, чем падение.
     */
    private String formatPercent(BigDecimal percent) {
        return percent == null ? "?" : percent.stripTrailingZeros().toPlainString();
    }
}
