package com.microexpense.tracker.application.dto;

public record AuthResult(String userId, String email, String fullName, AuthToken token) {
}
