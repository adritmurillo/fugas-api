package com.microexpense.tracker.infrastructure.adapter.in.web.dto;

import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.EntryKind;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.IncomeCategory;
import com.microexpense.tracker.domain.model.PendingTransaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record PendingTransactionResponse(
        String id,
        EntryKind entryKind,
        LocalDate date,
        BigDecimal originalAmount,
        CurrencyCode originalCurrency,
        BigDecimal exchangeRateToPen,
        BigDecimal baseAmountPen,
        ExpenseCategory expenseCategory,
        ExpenseNature expenseNature,
        IncomeCategory incomeCategory,
        String description,
        String sourceChannel,
        Instant createdAt
) {
    public static PendingTransactionResponse fromDomain(PendingTransaction tx) {
        return new PendingTransactionResponse(
                tx.id(),
                tx.entryKind(),
                tx.date(),
                tx.originalMoney().amount(),
                tx.originalMoney().currency(),
                tx.exchangeRateToPen(),
                tx.baseAmountPen().amount(),
                tx.expenseCategory(),
                tx.expenseNature(),
                tx.incomeCategory(),
                tx.description(),
                tx.sourceChannel(),
                tx.createdAt()
        );
    }
}
