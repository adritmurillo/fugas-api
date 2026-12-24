package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity;

import com.microexpense.tracker.domain.model.EntryKind;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.IncomeCategory;
import com.microexpense.tracker.domain.model.MerchantRule;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "merchant_rules")
public class MerchantRuleJpaEntity {

    @EmbeddedId
    private MerchantRuleId id;

    @Column(name = "display_name", length = 120, nullable = false)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(name = "expense_category", length = 32)
    private ExpenseCategory expenseCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "expense_nature", length = 16)
    private ExpenseNature expenseNature;

    @Enumerated(EnumType.STRING)
    @Column(name = "income_category", length = 32)
    private IncomeCategory incomeCategory;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected MerchantRuleJpaEntity() {
    }

    public static MerchantRuleJpaEntity fromDomain(MerchantRule rule) {
        MerchantRuleJpaEntity entity = new MerchantRuleJpaEntity();
        entity.id = new MerchantRuleId(rule.userId(), rule.entryKind().name(), rule.merchantKey());
        entity.displayName = rule.displayName();
        entity.expenseCategory = rule.expenseCategory();
        entity.expenseNature = rule.expenseNature();
        entity.incomeCategory = rule.incomeCategory();
        entity.updatedAt = rule.updatedAt();
        return entity;
    }

    public void updateFromDomain(MerchantRule rule) {
        this.displayName = rule.displayName();
        this.expenseCategory = rule.expenseCategory();
        this.expenseNature = rule.expenseNature();
        this.incomeCategory = rule.incomeCategory();
        this.updatedAt = rule.updatedAt();
    }

    public MerchantRule toDomain() {
        return MerchantRule.reconstitute(
                id.getUserId(),
                EntryKind.valueOf(id.getEntryKind()),
                id.getMerchantKey(),
                displayName,
                expenseCategory,
                expenseNature,
                incomeCategory,
                updatedAt
        );
    }
}
