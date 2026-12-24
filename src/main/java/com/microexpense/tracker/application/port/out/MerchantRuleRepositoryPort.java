package com.microexpense.tracker.application.port.out;

import com.microexpense.tracker.domain.model.EntryKind;
import com.microexpense.tracker.domain.model.MerchantRule;

import java.util.List;
import java.util.Optional;

/**
 * Tenant-scoped outbound port for per-user learned merchant categorization rules.
 */
public interface MerchantRuleRepositoryPort {

    List<MerchantRule> findAllByUserId(String userId);

    Optional<MerchantRule> findByUserIdAndKindAndKey(String userId, EntryKind entryKind, String merchantKey);

    void save(MerchantRule rule);

    boolean deleteByUserIdAndKindAndKey(String userId, EntryKind entryKind, String merchantKey);

    void deleteAllByUserId(String userId);
}
