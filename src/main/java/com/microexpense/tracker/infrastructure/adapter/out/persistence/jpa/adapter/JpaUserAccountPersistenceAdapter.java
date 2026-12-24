package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.adapter;

import com.microexpense.tracker.application.port.out.UserAccountRepositoryPort;
import com.microexpense.tracker.domain.model.UserAccount;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.UserAccountJpaEntity;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository.SpringDataUserAccountRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;

public class JpaUserAccountPersistenceAdapter implements UserAccountRepositoryPort {

    private final SpringDataUserAccountRepository repository;

    public JpaUserAccountPersistenceAdapter(SpringDataUserAccountRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserAccount> findByEmail(String normalizedEmail) {
        return repository.findByEmail(normalizedEmail).map(UserAccountJpaEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByEmail(String normalizedEmail) {
        return repository.existsByEmail(normalizedEmail);
    }

    @Override
    @Transactional
    public void save(UserAccount user) {
        Objects.requireNonNull(user);
        repository.save(UserAccountJpaEntity.fromDomain(user));
    }

    @Override
    @Transactional
    public boolean deleteById(String userId) {
        return repository.deleteByIdReturningCount(userId) > 0;
    }
}
