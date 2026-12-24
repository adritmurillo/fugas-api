package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity;

import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.Income;
import com.microexpense.tracker.domain.model.IncomeCategory;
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
@Table(name = "incomes")
public class IncomeJpaEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;

    @Column(name = "income_date", nullable = false)
    private LocalDate incomeDate;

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
    private IncomeCategory category;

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

    protected IncomeJpaEntity() {
    }

    public static IncomeJpaEntity fromDomain(Income income, Instant now) {
        IncomeJpaEntity entity = new IncomeJpaEntity();
        entity.id = income.id();
        entity.userId = income.userId();
        entity.applyDomainFields(income);
        entity.createdAt = income.createdAt() != null ? income.createdAt() : now;
        entity.updatedAt = now;
        entity.deletedAt = null;
        return entity;
    }

    public void updateFromSync(Income income, Instant now) {
        applyDomainFields(income);
        this.updatedAt = now;
        this.deletedAt = null;
    }

    private void applyDomainFields(Income income) {
        this.incomeDate = income.date();
        this.originalAmount = income.originalAmount().amount();
        this.originalCurrency = income.originalAmount().currency();
        this.exchangeRateToPen = income.exchangeRateToPen();
        this.baseAmountPen = income.baseAmountPen().amount();
        this.category = income.category();
        this.description = income.description();
        this.source = income.source();
        this.externalHash = income.externalHash();
    }

    public Income toDomain() {
        return Income.reconstitute(
                id, userId, incomeDate, Money.of(originalAmount, originalCurrency),
                exchangeRateToPen, Money.pen(baseAmountPen), category, description, source, externalHash, createdAt
        );
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getExternalHash() { return externalHash; }
    public boolean isDeleted() { return deletedAt != null; }
}
