package com.microexpense.tracker.infrastructure.adapter.in.web.dto;

import com.microexpense.tracker.domain.model.EntryKind;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.IncomeCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpsertMerchantRuleRequest(
        @NotNull(message = "EntryKind is required.")
        EntryKind entryKind,
        @NotBlank(message = "Merchant name is required.")
        @Size(max = 120, message = "Merchant name cannot exceed 120 characters.")
        String merchantName,
        ExpenseCategory expenseCategory,
        ExpenseNature expenseNature,
        IncomeCategory incomeCategory
) {
}
