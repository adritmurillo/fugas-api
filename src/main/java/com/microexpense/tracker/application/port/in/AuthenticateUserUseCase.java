package com.microexpense.tracker.application.port.in;

import com.microexpense.tracker.application.dto.AuthResult;
import com.microexpense.tracker.application.dto.LoginUserCommand;
import com.microexpense.tracker.application.dto.RegisterUserCommand;

/**
 * Inbound port for user registration, JWT authentication, and account deletion (right to be forgotten).
 */
public interface AuthenticateUserUseCase {

    AuthResult register(RegisterUserCommand command);

    AuthResult login(LoginUserCommand command);

    void deleteAccount(String userId);
}
