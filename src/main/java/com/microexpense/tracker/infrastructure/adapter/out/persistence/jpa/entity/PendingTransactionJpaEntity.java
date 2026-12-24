package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity;

import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.EntryKind;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.IncomeCategory;
import com.microexpense.tracker.domain.model.Money;
import com.microexpense.tracker.domain.model.PendingTransaction;
import com.microexpense.tracker.domain.model.PendingTransactionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "pending_transactions")
public class PendingTransactionJpaEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_kind", length = 16, nullable = false)
    private EntryKind entryKind;

    @Column(name = "tx_date", nullable = false)
    private LocalDate txDate;

    @Column(name = "original_amount", precision = 14, scale = 2, nullable = false)
    private BigDecimal originalAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "original_currency", length = 3, nullable = false)
    private CurrencyCode originalCurrency;

    @Column(name = "exchange_rate_to_pen", precision = 12, scale = 4, nullable = false)
    private BigDecimal exchangeRateToPen;

    @Column(name = "base_amount_pen", precision = 14, scale = 2, nullable = false)
    private BigDecimal baseAmountPen;

    @Enumerated(EnumType.STRING)
    @Column(name = "expense_category", length = 32)
    private ExpenseCategory expenseCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "expense_nature", length = 16)
    private ExpenseNature expenseNature;

    @Enumerated(EnumType.STRING)
    @Column(name = "income_category", length = 32)
    private IncomeCategory incomeCategory;

    @Column(name = "description", length = 120, nullable = false)
    private String description;

    @Column(name = "source_channel", length = 32, nullable = false)
    private String sourceChannel;

    @Column(name = "external_hash", length = 64)
    private String externalHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 16, nullable = false)
    private PendingTransactionStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected PendingTransactionJpaEntity() {
    }

    public static PendingTransactionJpaEntity fromDomain(PendingTransaction tx) {
        PendingTransactionJpaEntity entity = new PendingTransactionJpaEntity();
        entity.id = tx.id();
        entity.userId = tx.userId();
        entity.entryKind = tx.entryKind();
        entity.txDate = tx.date();
        entity.originalAmount = tx.originalMoney().amount();
        entity.originalCurrency = tx.originalMoney().currency();
        entity.exchangeRateToPen = tx.exchangeRateToPen();
        entity.baseAmountPen = tx.baseAmountPen().amount();
        entity.expenseCategory = tx.expenseCategory();
        entity.expenseNature = tx.expenseNature();
        entity.incomeCategory = tx.incomeCategory();
        entity.description = tx.description();
        entity.sourceChannel = tx.sourceChannel();
        entity.externalHash = tx.externalHash();
        entity.status = tx.status();
        entity.createdAt = tx.createdAt();
        entity.resolvedAt = tx.resolvedAt();
        return entity;
    }

    public void updateResolution(PendingTransactionStatus newStatus, Instant resolvedAt) {
        this.status = newStatus;
        this.resolvedAt = resolvedAt;
    }

    public PendingTransaction toDomain() {
        return PendingTransaction.reconstitute(
                id,
                userId,
                entryKind,
                txDate,
                Money.of(originalAmount, originalCurrency),
                exchangeRateToPen,
                expenseCategory,
                expenseNature,
                incomeCategory,
                description,
                sourceChannel,
                externalHash,
                status,
                createdAt,
                resolvedAt
        );
    }
}
