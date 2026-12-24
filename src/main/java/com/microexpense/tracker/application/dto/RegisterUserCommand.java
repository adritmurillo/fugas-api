package com.microexpense.tracker.application.dto;

public record RegisterUserCommand(String email, String rawPassword, String fullName) {
}
