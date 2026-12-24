package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity;

import com.microexpense.tracker.domain.model.SavingsGoal;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "savings_goals")
public class SavingsGoalJpaEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;

    @Column(name = "name", length = 60, nullable = false)
    private String name;

    @Column(name = "target_amount_pen", precision = 14, scale = 2, nullable = false)
    private BigDecimal targetAmountPen;

    @Column(name = "saved_amount_pen", precision = 14, scale = 2, nullable = false)
    private BigDecimal savedAmountPen;

    @Column(name = "target_date")
    private LocalDate targetDate;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected SavingsGoalJpaEntity() {
    }

    public static SavingsGoalJpaEntity fromDomain(SavingsGoal goal, Instant now) {
        SavingsGoalJpaEntity entity = new SavingsGoalJpaEntity();
        entity.id = goal.id();
        entity.userId = goal.userId();
        entity.name = goal.name();
        entity.targetAmountPen = goal.targetAmount().amount();
        entity.savedAmountPen = goal.savedAmount().amount();
        entity.targetDate = goal.targetDate();
        entity.updatedAt = now;
        entity.deletedAt = null;
        return entity;
    }

    public void updateFromDomain(SavingsGoal goal, Instant now) {
        this.name = goal.name();
        this.targetAmountPen = goal.targetAmount().amount();
        this.savedAmountPen = goal.savedAmount().amount();
        this.targetDate = goal.targetDate();
        this.updatedAt = now;
        this.deletedAt = null;
    }

    public SavingsGoal toDomain() {
        return SavingsGoal.reconstitute(id, userId, name, targetAmountPen, savedAmountPen, targetDate);
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public Long getVersion() { return version; }
    public boolean isDeleted() { return deletedAt != null; }
}
