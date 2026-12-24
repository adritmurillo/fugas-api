package com.microexpense.tracker.infrastructure.adapter.in.web;

import com.microexpense.tracker.application.dto.AuthResult;
import com.microexpense.tracker.application.dto.LoginUserCommand;
import com.microexpense.tracker.application.dto.RegisterUserCommand;
import com.microexpense.tracker.application.port.in.AuthenticateUserUseCase;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.AuthResponse;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.LoginRequest;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.RegisterRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication & Privacy", description = "Register, obtain HS256 JWT tokens, and permanently erase user account data")
public class AuthController {

    private final AuthenticateUserUseCase authenticateUserUseCase;

    public AuthController(AuthenticateUserUseCase authenticateUserUseCase) {
        this.authenticateUserUseCase = authenticateUserUseCase;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new user account and receive a Bearer JWT")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        AuthResult result = authenticateUserUseCase.register(new RegisterUserCommand(
                request.email(), request.password(), request.fullName()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(AuthResponse.fromResult(result));
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate with email + password and receive a Bearer JWT")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthResult result = authenticateUserUseCase.login(new LoginUserCommand(
                request.email(), request.password()
        ));
        return ResponseEntity.ok(AuthResponse.fromResult(result));
    }

    @DeleteMapping("/account")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Right to be forgotten: permanently delete the authenticated user and all financial records")
    public ResponseEntity<Void> deleteAuthenticatedAccount(Authentication authentication) {
        authenticateUserUseCase.deleteAccount(authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
