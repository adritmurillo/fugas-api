package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class MerchantRuleId implements Serializable {

    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;

    @Column(name = "entry_kind", length = 16, nullable = false)
    private String entryKind;

    @Column(name = "merchant_key", length = 120, nullable = false)
    private String merchantKey;

    protected MerchantRuleId() {
    }

    public MerchantRuleId(String userId, String entryKind, String merchantKey) {
        this.userId = userId;
        this.entryKind = entryKind;
        this.merchantKey = merchantKey;
    }

    public String getUserId() { return userId; }
    public String getEntryKind() { return entryKind; }
    public String getMerchantKey() { return merchantKey; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MerchantRuleId that)) return false;
        return Objects.equals(userId, that.userId)
                && Objects.equals(entryKind, that.entryKind)
                && Objects.equals(merchantKey, that.merchantKey);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, entryKind, merchantKey);
    }
}
