package com.microexpense.tracker.application.dto;

public record AuthToken(String accessToken, String tokenType, long expiresInSeconds) {
}
