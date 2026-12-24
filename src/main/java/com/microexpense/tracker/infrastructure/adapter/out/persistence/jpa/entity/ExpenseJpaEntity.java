package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity;

import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.Money;
import com.microexpense.tracker.domain.model.TransactionSource;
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
@Table(name = "expenses")
public class ExpenseJpaEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;

    @Column(name = "expense_date", nullable = false)
    private LocalDate expenseDate;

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
    @Column(name = "category", length = 32, nullable = false)
    private ExpenseCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", length = 16, nullable = false)
    private ExpenseNature nature;

    @Column(name = "description", length = 120, nullable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", length = 32, nullable = false)
    private TransactionSource source;

    @Column(name = "external_hash", length = 64)
    private String externalHash;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected ExpenseJpaEntity() {
    }

    public static ExpenseJpaEntity fromDomain(Expense expense, Instant now) {
        ExpenseJpaEntity entity = new ExpenseJpaEntity();
        entity.id = expense.id();
        entity.userId = expense.userId();
        entity.applyDomainFields(expense);
        entity.createdAt = expense.createdAt() != null ? expense.createdAt() : now;
        entity.updatedAt = now;
        entity.deletedAt = null;
        return entity;
    }

    public void updateFromSync(Expense expense, Instant now) {
        applyDomainFields(expense);
        this.updatedAt = now;
        this.deletedAt = null;
    }

    private void applyDomainFields(Expense expense) {
        this.expenseDate = expense.date();
        this.originalAmount = expense.originalAmount().amount();
        this.originalCurrency = expense.originalAmount().currency();
        this.exchangeRateToPen = expense.exchangeRateToPen();
        this.baseAmountPen = expense.baseAmountPen().amount();
        this.category = expense.category();
        this.nature = expense.nature();
        this.description = expense.description();
        this.source = expense.source();
        this.externalHash = expense.externalHash();
    }

    public Expense toDomain() {
        return Expense.reconstitute(
                id, userId, expenseDate, Money.of(originalAmount, originalCurrency),
                exchangeRateToPen, Money.pen(baseAmountPen), category, nature, description, source, externalHash, createdAt
        );
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getExternalHash() { return externalHash; }
    public boolean isDeleted() { return deletedAt != null; }
}
