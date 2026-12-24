package com.microexpense.tracker.application.usecase;

import com.microexpense.tracker.application.dto.AuthResult;
import com.microexpense.tracker.application.dto.AuthToken;
import com.microexpense.tracker.application.dto.LoginUserCommand;
import com.microexpense.tracker.application.dto.RegisterUserCommand;
import com.microexpense.tracker.application.port.in.AuthenticateUserUseCase;
import com.microexpense.tracker.application.port.out.BudgetRepositoryPort;
import com.microexpense.tracker.application.port.out.ExpenseRepositoryPort;
import com.microexpense.tracker.application.port.out.IncomeRepositoryPort;
import com.microexpense.tracker.application.port.out.MerchantRuleRepositoryPort;
import com.microexpense.tracker.application.port.out.PasswordHasherPort;
import com.microexpense.tracker.application.port.out.PendingTransactionRepositoryPort;
import com.microexpense.tracker.application.port.out.SavingsGoalRepositoryPort;
import com.microexpense.tracker.application.port.out.TokenGeneratorPort;
import com.microexpense.tracker.application.port.out.UserAccountRepositoryPort;
import com.microexpense.tracker.domain.exception.AuthenticationFailedException;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.exception.DuplicateResourceException;
import com.microexpense.tracker.domain.model.UserAccount;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;

/**
 * Pure application service managing registration, BCrypt login, JWT issuance, and account deletion.
 */
public class AuthApplicationService implements AuthenticateUserUseCase {

    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 72; // BCrypt effective limit

    private final UserAccountRepositoryPort userRepositoryPort;
    private final PasswordHasherPort passwordHasherPort;
    private final TokenGeneratorPort tokenGeneratorPort;
    private final ExpenseRepositoryPort expenseRepositoryPort;
    private final IncomeRepositoryPort incomeRepositoryPort;
    private final BudgetRepositoryPort budgetRepositoryPort;
    private final SavingsGoalRepositoryPort savingsGoalRepositoryPort;
    private final PendingTransactionRepositoryPort pendingRepositoryPort;
    private final MerchantRuleRepositoryPort ruleRepositoryPort;
    private final Clock clock;

    public AuthApplicationService(
            UserAccountRepositoryPort userRepositoryPort,
            PasswordHasherPort passwordHasherPort,
            TokenGeneratorPort tokenGeneratorPort,
            ExpenseRepositoryPort expenseRepositoryPort,
            IncomeRepositoryPort incomeRepositoryPort,
            BudgetRepositoryPort budgetRepositoryPort,
            SavingsGoalRepositoryPort savingsGoalRepositoryPort,
            Clock clock
    ) {
        this(
                userRepositoryPort, passwordHasherPort, tokenGeneratorPort,
                expenseRepositoryPort, incomeRepositoryPort, budgetRepositoryPort,
                savingsGoalRepositoryPort, null, null, clock
        );
    }

    public AuthApplicationService(
            UserAccountRepositoryPort userRepositoryPort,
            PasswordHasherPort passwordHasherPort,
            TokenGeneratorPort tokenGeneratorPort,
            ExpenseRepositoryPort expenseRepositoryPort,
            IncomeRepositoryPort incomeRepositoryPort,
            BudgetRepositoryPort budgetRepositoryPort,
            SavingsGoalRepositoryPort savingsGoalRepositoryPort,
            PendingTransactionRepositoryPort pendingRepositoryPort,
            MerchantRuleRepositoryPort ruleRepositoryPort,
            Clock clock
    ) {
        this.userRepositoryPort = Objects.requireNonNull(userRepositoryPort);
        this.passwordHasherPort = Objects.requireNonNull(passwordHasherPort);
        this.tokenGeneratorPort = Objects.requireNonNull(tokenGeneratorPort);
        this.expenseRepositoryPort = Objects.requireNonNull(expenseRepositoryPort);
        this.incomeRepositoryPort = Objects.requireNonNull(incomeRepositoryPort);
        this.budgetRepositoryPort = Objects.requireNonNull(budgetRepositoryPort);
        this.savingsGoalRepositoryPort = Objects.requireNonNull(savingsGoalRepositoryPort);
        this.pendingRepositoryPort = pendingRepositoryPort;
        this.ruleRepositoryPort = ruleRepositoryPort;
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public AuthResult register(RegisterUserCommand command) {
        Objects.requireNonNull(command, "RegisterUserCommand must not be null.");
        validateRawPassword(command.rawPassword());

        String normalizedEmail = normalizeEmail(command.email());
        if (userRepositoryPort.existsByEmail(normalizedEmail)) {
            throw new DuplicateResourceException("An account with email '" + normalizedEmail + "' already exists.");
        }

        String encodedHash = passwordHasherPort.hash(command.rawPassword());
        UserAccount user = UserAccount.create(normalizedEmail, encodedHash, command.fullName(), Instant.now(clock));
        userRepositoryPort.save(user);

        AuthToken token = tokenGeneratorPort.issueAccessToken(user);
        return new AuthResult(user.id(), user.email(), user.fullName(), token);
    }

    @Override
    public AuthResult login(LoginUserCommand command) {
        Objects.requireNonNull(command, "LoginUserCommand must not be null.");
        if (command.email() == null || command.rawPassword() == null || command.rawPassword().isEmpty()) {
            throw new AuthenticationFailedException("Invalid email or password.");
        }

        String normalizedEmail = command.email().trim().toLowerCase(Locale.ROOT);
        UserAccount user = userRepositoryPort.findByEmail(normalizedEmail)
                .orElseThrow(() -> new AuthenticationFailedException("Invalid email or password."));

        if (!passwordHasherPort.matches(command.rawPassword(), user.passwordHash())) {
            throw new AuthenticationFailedException("Invalid email or password.");
        }

        AuthToken token = tokenGeneratorPort.issueAccessToken(user);
        return new AuthResult(user.id(), user.email(), user.fullName(), token);
    }

    @Override
    public void deleteAccount(String userId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        expenseRepositoryPort.deleteAllByUserId(validUserId);
        incomeRepositoryPort.deleteAllByUserId(validUserId);
        budgetRepositoryPort.deleteAllByUserId(validUserId);
        savingsGoalRepositoryPort.deleteAllByUserId(validUserId);
        if (pendingRepositoryPort != null) {
            pendingRepositoryPort.deleteAllByUserId(validUserId);
        }
        if (ruleRepositoryPort != null) {
            ruleRepositoryPort.deleteAllByUserId(validUserId);
        }
        userRepositoryPort.deleteById(validUserId);
    }

    private String normalizeEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            throw new DomainValidationException("Email must not be blank.");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private void validateRawPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new DomainValidationException(
                    "Password must be at least " + MIN_PASSWORD_LENGTH + " characters long."
            );
        }
        if (rawPassword.length() > MAX_PASSWORD_LENGTH) {
            throw new DomainValidationException(
                    "Password cannot exceed " + MAX_PASSWORD_LENGTH + " characters."
            );
        }
    }
}
