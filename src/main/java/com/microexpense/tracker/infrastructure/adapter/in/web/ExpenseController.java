package com.microexpense.tracker.infrastructure.adapter.in.web;

import com.microexpense.tracker.application.dto.LogExpenseCommand;
import com.microexpense.tracker.application.port.in.GetAnalyticsUseCase;
import com.microexpense.tracker.application.port.in.ManageExpensesUseCase;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.CreateExpenseRequest;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.ExpenseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/expenses")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Expenses", description = "Log, list, and delete personal or business expenses (PEN/USD)")
public class ExpenseController {

    private static final int MAX_LIST_LIMIT = 500;

    private final ManageExpensesUseCase manageExpensesUseCase;
    private final GetAnalyticsUseCase getAnalyticsUseCase;

    public ExpenseController(
            ManageExpensesUseCase manageExpensesUseCase,
            GetAnalyticsUseCase getAnalyticsUseCase
    ) {
        this.manageExpensesUseCase = manageExpensesUseCase;
        this.getAnalyticsUseCase = getAnalyticsUseCase;
    }

    @PostMapping
    @Operation(summary = "Log a new expense (FIXED, REGULAR, or MICRO in PEN or USD)")
    public ResponseEntity<ExpenseResponse> logExpense(
            Authentication authentication,
            @Valid @RequestBody CreateExpenseRequest request
    ) {
        LocalDate effectiveDate = request.date() != null ? request.date() : getAnalyticsUseCase.getToday();
        CurrencyCode currency = request.currency() != null ? request.currency() : CurrencyCode.PEN;
        BigDecimal rate = (currency == CurrencyCode.PEN && request.exchangeRateToPen() == null)
                ? BigDecimal.ONE
                : request.exchangeRateToPen();

        Expense created = manageExpensesUseCase.logExpense(authentication.getName(), new LogExpenseCommand(
                effectiveDate,
                request.amount(),
                currency,
                rate,
                request.category(),
                request.nature(),
                request.description()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(ExpenseResponse.fromDomain(created));
    }

    @GetMapping
    @Operation(summary = "List recent expenses for the authenticated user")
    public List<ExpenseResponse> listRecentExpenses(
            Authentication authentication,
            @RequestParam(defaultValue = "20") int limit
    ) {
        if (limit < 1 || limit > MAX_LIST_LIMIT) {
            throw new DomainValidationException("Limit must be between 1 and " + MAX_LIST_LIMIT + ".");
        }
        return manageExpensesUseCase.getRecentExpenses(authentication.getName(), limit).stream()
                .map(ExpenseResponse::fromDomain)
                .toList();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an expense owned by the authenticated user")
    public ResponseEntity<Void> deleteExpense(Authentication authentication, @PathVariable String id) {
        boolean deleted = manageExpensesUseCase.deleteExpense(authentication.getName(), id);
        return deleted ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }
}
