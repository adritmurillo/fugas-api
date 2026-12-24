package com.microexpense.tracker.infrastructure.adapter.out.persistence.csv;

import com.microexpense.tracker.application.port.out.MerchantRuleRepositoryPort;
import com.microexpense.tracker.domain.model.EntryKind;
import com.microexpense.tracker.domain.model.MerchantRule;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight in-memory adapter active only under the legacy CLI/CSV profile.
 */
public class InMemoryMerchantRulePersistenceAdapter implements MerchantRuleRepositoryPort {

    private final Map<String, MerchantRule> store = new ConcurrentHashMap<>();

    @Override
    public List<MerchantRule> findAllByUserId(String userId) {
        return store.values().stream().filter(r -> r.userId().equals(userId)).toList();
    }

    @Override
    public Optional<MerchantRule> findByUserIdAndKindAndKey(String userId, EntryKind entryKind, String merchantKey) {
        return Optional.ofNullable(store.get(key(userId, entryKind, merchantKey)));
    }

    @Override
    public void save(MerchantRule rule) {
        store.put(key(rule.userId(), rule.entryKind(), rule.merchantKey()), rule);
    }

    @Override
    public boolean deleteByUserIdAndKindAndKey(String userId, EntryKind entryKind, String merchantKey) {
        return store.remove(key(userId, entryKind, merchantKey)) != null;
    }

    @Override
    public void deleteAllByUserId(String userId) {
        store.entrySet().removeIf(e -> e.getValue().userId().equals(userId));
    }

    private static String key(String userId, EntryKind kind, String merchantKey) {
        return userId + "|" + kind.name() + "|" + merchantKey;
    }
}
