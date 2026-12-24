package com.microexpense.tracker.infrastructure.adapter.in.web.dto;

import com.microexpense.tracker.application.dto.AuthResult;

public record AuthResponse(
        String userId,
        String email,
        String fullName,
        String accessToken,
        String tokenType,
        long expiresInSeconds
) {

    public static AuthResponse fromResult(AuthResult result) {
        return new AuthResponse(
                result.userId(),
                result.email(),
                result.fullName(),
                result.token().accessToken(),
                result.token().tokenType(),
                result.token().expiresInSeconds()
        );
    }
}
