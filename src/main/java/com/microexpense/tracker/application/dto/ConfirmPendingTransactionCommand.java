package com.microexpense.tracker.application.dto;

import com.microexpense.tracker.domain.model.EntryKind;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.IncomeCategory;

import java.time.LocalDate;

public record ConfirmPendingTransactionCommand(
        EntryKind entryKind,
        LocalDate date,
        ExpenseCategory expenseCategory,
        ExpenseNature expenseNature,
        IncomeCategory incomeCategory,
        String description,
        boolean rememberRule
) {
}
