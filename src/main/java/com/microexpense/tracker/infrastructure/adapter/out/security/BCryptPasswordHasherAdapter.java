package com.microexpense.tracker.infrastructure.adapter.out.security;

import com.microexpense.tracker.application.port.out.PasswordHasherPort;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Objects;

/**
 * Outbound security adapter delegating password hashing to Spring Security BCrypt.
 */
public class BCryptPasswordHasherAdapter implements PasswordHasherPort {

    private final PasswordEncoder passwordEncoder;

    public BCryptPasswordHasherAdapter(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = Objects.requireNonNull(passwordEncoder, "PasswordEncoder must not be null.");
    }

    @Override
    public String hash(String rawPassword) {
        return passwordEncoder.encode(rawPassword);
    }

    @Override
    public boolean matches(String rawPassword, String encodedHash) {
        return passwordEncoder.matches(rawPassword, encodedHash);
    }
}
