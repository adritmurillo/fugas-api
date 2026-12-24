package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.adapter;

import com.microexpense.tracker.application.port.out.MerchantRuleRepositoryPort;
import com.microexpense.tracker.domain.model.EntryKind;
import com.microexpense.tracker.domain.model.MerchantRule;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.MerchantRuleId;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.MerchantRuleJpaEntity;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository.SpringDataMerchantRuleRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class JpaMerchantRulePersistenceAdapter implements MerchantRuleRepositoryPort {

    private final SpringDataMerchantRuleRepository repository;

    public JpaMerchantRulePersistenceAdapter(SpringDataMerchantRuleRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MerchantRule> findAllByUserId(String userId) {
        return repository.findAllByIdUserIdOrderByUpdatedAtDesc(userId).stream()
                .map(MerchantRuleJpaEntity::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MerchantRule> findByUserIdAndKindAndKey(String userId, EntryKind entryKind, String merchantKey) {
        return repository.findById(new MerchantRuleId(userId, entryKind.name(), merchantKey))
                .map(MerchantRuleJpaEntity::toDomain);
    }

    @Override
    @Transactional
    public void save(MerchantRule rule) {
        Objects.requireNonNull(rule);
        MerchantRuleId id = new MerchantRuleId(rule.userId(), rule.entryKind().name(), rule.merchantKey());
        Optional<MerchantRuleJpaEntity> existing = repository.findById(id);
        if (existing.isPresent()) {
            existing.get().updateFromDomain(rule);
            repository.save(existing.get());
        } else {
            repository.save(MerchantRuleJpaEntity.fromDomain(rule));
        }
    }

    @Override
    @Transactional
    public boolean deleteByUserIdAndKindAndKey(String userId, EntryKind entryKind, String merchantKey) {
        return repository.deleteByUserAndKindAndKey(userId, entryKind.name(), merchantKey) > 0;
    }

    @Override
    @Transactional
    public void deleteAllByUserId(String userId) {
        repository.deleteAllByUserId(userId);
    }
}
