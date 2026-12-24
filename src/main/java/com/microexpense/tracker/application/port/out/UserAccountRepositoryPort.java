package com.microexpense.tracker.application.port.out;

import com.microexpense.tracker.domain.model.UserAccount;

import java.util.Optional;

/**
 * Outbound port for user account persistence and account deletion (right to be forgotten).
 */
public interface UserAccountRepositoryPort {

    Optional<UserAccount> findByEmail(String normalizedEmail);

    boolean existsByEmail(String normalizedEmail);

    void save(UserAccount user);

    boolean deleteById(String userId);
}
