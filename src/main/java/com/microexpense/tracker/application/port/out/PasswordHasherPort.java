package com.microexpense.tracker.application.port.out;

/**
 * Outbound port abstracting password hashing (BCrypt in infrastructure) so application remains framework-free.
 */
public interface PasswordHasherPort {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String encodedHash);
}
