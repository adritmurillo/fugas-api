package com.microexpense.tracker.domain.model;

import com.microexpense.tracker.domain.exception.DomainValidationException;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Pure domain entity representing a registered user account (tenant boundary).
 */
public record UserAccount(
        String id,
        String email,
        String passwordHash,
        String fullName,
        Instant createdAt
) {

    public static final String DEFAULT_LOCAL_USER_ID = "local-user";

    private static final int MAX_EMAIL_LENGTH = 120;
    private static final int MAX_NAME_LENGTH = 80;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    public UserAccount {
        Objects.requireNonNull(id, "User ID must not be null.");
        id = id.trim();
        if (id.isEmpty() || id.length() > 36 || id.chars().anyMatch(Character::isWhitespace)) {
            throw new DomainValidationException("User ID must be 1..36 non-whitespace characters.");
        }

        Objects.requireNonNull(email, "Email must not be null.");
        email = email.trim().toLowerCase(Locale.ROOT);
        if (email.isEmpty() || email.length() > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new DomainValidationException("Email format is invalid.");
        }

        Objects.requireNonNull(passwordHash, "Password hash must not be null.");
        passwordHash = passwordHash.trim();
        if (passwordHash.isEmpty()) {
            throw new DomainValidationException("Password hash must not be blank.");
        }

        Objects.requireNonNull(fullName, "Full name must not be null.");
        fullName = fullName.trim();
        if (fullName.isEmpty() || fullName.length() > MAX_NAME_LENGTH) {
            throw new DomainValidationException("Full name must be between 1 and " + MAX_NAME_LENGTH + " characters.");
        }

        Objects.requireNonNull(createdAt, "Created timestamp must not be null.");
    }

    public static UserAccount create(String email, String passwordHash, String fullName, Instant createdAt) {
        return new UserAccount(UUID.randomUUID().toString(), email, passwordHash, fullName, createdAt);
    }

    public static UserAccount reconstitute(
            String id,
            String email,
            String passwordHash,
            String fullName,
            Instant createdAt
    ) {
        return new UserAccount(id, email, passwordHash, fullName, createdAt);
    }

    public static String requireValidUserId(String userId) {
        Objects.requireNonNull(userId, "User ID must not be null.");
        String normalized = userId.trim();
        if (normalized.isEmpty() || normalized.length() > 36 || normalized.chars().anyMatch(Character::isWhitespace)) {
            throw new DomainValidationException("User ID must be 1..36 non-whitespace characters.");
        }
        return normalized;
    }
}
