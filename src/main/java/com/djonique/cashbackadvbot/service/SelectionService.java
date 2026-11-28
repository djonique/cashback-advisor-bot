package com.djonique.cashbackadvbot.service;

import com.djonique.cashbackadvbot.domain.*;
import com.djonique.cashbackadvbot.dto.ActiveSelectionDto;
import com.djonique.cashbackadvbot.dto.SelectionInput;
import com.djonique.cashbackadvbot.exception.ValidationException;
import com.djonique.cashbackadvbot.repository.UserBankSelectionRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class SelectionService {

    private final UserBankSelectionRepository userBankSelectionRepository;
    private final BankCatalogService bankCatalogService;
    private final EntityManager entityManager;
    private final TimeZoneService timeZoneService;

    @Transactional(readOnly = true)
    public List<ActiveSelectionDto> getActiveSelections(Long userId) {
        String yearMonth = timeZoneService.currentMonth(userId);
        return userBankSelectionRepository.findAllByUserIdAndYearMonth(userId, yearMonth).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public void replaceSelection(Long userId, Long bankId, List<SelectionInput> items) {
        String yearMonth = timeZoneService.currentMonth(userId);
        List<SelectionInput> safeItems = items == null ? List.of() : items;

        safeItems.forEach(this::validatePercent);

        if (!safeItems.isEmpty()) {
            Set<Long> allowedCategoryIds = bankCatalogService.categoryIdsOfBank(bankId);
            safeItems.forEach(item -> validateCategoryBelongsToBank(item, allowedCategoryIds));
        }

        log.info("Saving selection: userId={}, bankId={}, items={}", userId, bankId, safeItems);

        userBankSelectionRepository.deleteSelection(userId, bankId, yearMonth);

        if (safeItems.isEmpty()) {
            log.info("Выборы очищены: userId={}, bankId={}, yearMonth={}", userId, bankId, yearMonth);
            return;
        }

        Bank bank = entityManager.getReference(Bank.class, bankId);
        List<UserBankSelection> selections = safeItems.stream()
                .map(item -> createSelection(userId, bank, item, yearMonth))
                .toList();
        userBankSelectionRepository.saveAll(selections);
    }

    private ActiveSelectionDto toDto(UserBankSelection selection) {
        Bank bank = selection.getBank();
        Category category = selection.getCategory();
        // Локальное название берём из кэша справочника банков, без запроса в bank_category.
        String categoryName = bankCatalogService
                .findLocalCategoryName(bank.getId(), category.getId())
                .orElse(category.getName());
        return new ActiveSelectionDto(
                bank.getId(),
                bank.getName(),
                category.getId(),
                category.getSlug(),
                categoryName,
                selection.getCashbackPercent());
    }

    private UserBankSelection createSelection(Long userId, Bank bank, SelectionInput item, String yearMonth) {
        UserBankSelection selection = new UserBankSelection();
        selection.setUser(entityManager.getReference(AppUser.class, userId));
        selection.setBank(bank);
        selection.setCategory(entityManager.getReference(Category.class, item.categoryId()));
        selection.setYearMonth(yearMonth);
        selection.setCashbackPercent(item.percent());
        return selection;
    }

    private void validatePercent(SelectionInput item) {
        if (!CashbackPercent.isValid(item.percent())) {
            throw new ValidationException("Процент должен быть больше 0 и не больше 100");
        }
    }

    private void validateCategoryBelongsToBank(SelectionInput item, Set<Long> allowedCategoryIds) {
        if (!allowedCategoryIds.contains(item.categoryId())) {
            throw new ValidationException("Категория не принадлежит выбранному банку");
        }
    }
}
