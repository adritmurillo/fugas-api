package com.microexpense.tracker.application.dto;

import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.EntryKind;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.IncomeCategory;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreatePendingTransactionCommand(
        EntryKind entryKind,
        LocalDate date,
        BigDecimal amount,
        CurrencyCode currency,
        BigDecimal exchangeRateToPen,
        ExpenseCategory expenseCategory,
        ExpenseNature expenseNature,
        IncomeCategory incomeCategory,
        String description,
        String sourceChannel,
        String externalHash
) {
}
