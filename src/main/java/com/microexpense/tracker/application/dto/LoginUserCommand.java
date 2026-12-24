package com.microexpense.tracker.application.dto;

public record LoginUserCommand(String email, String rawPassword) {
}
