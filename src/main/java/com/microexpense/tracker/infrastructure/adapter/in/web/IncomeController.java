package com.microexpense.tracker.infrastructure.adapter.in.web;

import com.microexpense.tracker.application.dto.LogIncomeCommand;
import com.microexpense.tracker.application.port.in.GetAnalyticsUseCase;
import com.microexpense.tracker.application.port.in.ManageIncomesUseCase;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.Income;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.CreateIncomeRequest;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.IncomeResponse;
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
@RequestMapping("/api/v1/incomes")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Incomes", description = "Record variable incomes (salary, business sales, freelance) in PEN/USD")
public class IncomeController {

    private static final int MAX_LIST_LIMIT = 500;

    private final ManageIncomesUseCase manageIncomesUseCase;
    private final GetAnalyticsUseCase getAnalyticsUseCase;

    public IncomeController(
            ManageIncomesUseCase manageIncomesUseCase,
            GetAnalyticsUseCase getAnalyticsUseCase
    ) {
        this.manageIncomesUseCase = manageIncomesUseCase;
        this.getAnalyticsUseCase = getAnalyticsUseCase;
    }

    @PostMapping
    @Operation(summary = "Log an actual income inflow")
    public ResponseEntity<IncomeResponse> logIncome(
            Authentication authentication,
            @Valid @RequestBody CreateIncomeRequest request
    ) {
        LocalDate effectiveDate = request.date() != null ? request.date() : getAnalyticsUseCase.getToday();
        CurrencyCode currency = request.currency() != null ? request.currency() : CurrencyCode.PEN;
        BigDecimal rate = (currency == CurrencyCode.PEN && request.exchangeRateToPen() == null)
                ? BigDecimal.ONE
                : request.exchangeRateToPen();

        Income created = manageIncomesUseCase.logIncome(authentication.getName(), new LogIncomeCommand(
                effectiveDate,
                request.amount(),
                currency,
                rate,
                request.category(),
                request.description()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(IncomeResponse.fromDomain(created));
    }

    @GetMapping
    @Operation(summary = "List recent incomes for the authenticated user")
    public List<IncomeResponse> listRecentIncomes(
            Authentication authentication,
            @RequestParam(defaultValue = "20") int limit
    ) {
        if (limit < 1 || limit > MAX_LIST_LIMIT) {
            throw new DomainValidationException("Limit must be between 1 and " + MAX_LIST_LIMIT + ".");
        }
        return manageIncomesUseCase.getRecentIncomes(authentication.getName(), limit).stream()
                .map(IncomeResponse::fromDomain)
                .toList();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an income entry owned by the authenticated user")
    public ResponseEntity<Void> deleteIncome(Authentication authentication, @PathVariable String id) {
        boolean deleted = manageIncomesUseCase.deleteIncome(authentication.getName(), id);
        return deleted ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }
}
