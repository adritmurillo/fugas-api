package com.microexpense.tracker.infrastructure.adapter.in.web.dto;

import com.microexpense.tracker.domain.model.EntryKind;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.IncomeCategory;
import com.microexpense.tracker.domain.model.MerchantRule;

import java.time.Instant;

public record MerchantRuleResponse(
        EntryKind entryKind,
        String merchantKey,
        String displayName,
        ExpenseCategory expenseCategory,
        ExpenseNature expenseNature,
        IncomeCategory incomeCategory,
        Instant updatedAt
) {
    public static MerchantRuleResponse fromDomain(MerchantRule rule) {
        return new MerchantRuleResponse(
                rule.entryKind(),
                rule.merchantKey(),
                rule.displayName(),
                rule.expenseCategory(),
                rule.expenseNature(),
                rule.incomeCategory(),
                rule.updatedAt()
        );
    }
}
