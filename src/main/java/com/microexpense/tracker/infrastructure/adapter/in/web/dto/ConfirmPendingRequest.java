package com.microexpense.tracker.infrastructure.adapter.in.web.dto;

import com.microexpense.tracker.domain.model.EntryKind;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.IncomeCategory;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ConfirmPendingRequest(
        EntryKind entryKind,
        LocalDate date,
        ExpenseCategory expenseCategory,
        ExpenseNature expenseNature,
        IncomeCategory incomeCategory,
        @Size(max = 120, message = "Description cannot exceed 120 characters.")
        String description,
        Boolean rememberRule
) {
}
