package com.microexpense.tracker.infrastructure.adapter.in.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Email is required.")
        @Email(message = "Email format is invalid.")
        @Size(max = 120, message = "Email cannot exceed 120 characters.")
        String email,
        @NotBlank(message = "Password is required.")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters.")
        String password,
        @NotBlank(message = "Full name is required.")
        @Size(max = 80, message = "Full name cannot exceed 80 characters.")
        String fullName
) {
}
