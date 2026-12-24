package com.microexpense.tracker.infrastructure.adapter.in.web;

import com.microexpense.tracker.application.port.in.ManageBudgetUseCase;
import com.microexpense.tracker.domain.model.MonthlyBudget;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.BudgetResponse;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.SetBudgetRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;

@RestController
@RequestMapping("/api/v1/budgets")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Monthly Budgets", description = "Configure per-month spending limits in PEN")
public class BudgetController {

    private final ManageBudgetUseCase manageBudgetUseCase;

    public BudgetController(ManageBudgetUseCase manageBudgetUseCase) {
        this.manageBudgetUseCase = manageBudgetUseCase;
    }

    @PutMapping("/{yearMonth}")
    @Operation(summary = "Create or update the spending limit for YYYY-MM")
    public ResponseEntity<BudgetResponse> setMonthlyBudget(
            Authentication authentication,
            @PathVariable String yearMonth,
            @Valid @RequestBody SetBudgetRequest request
    ) {
        YearMonth parsedMonth = YearMonth.parse(yearMonth);
        MonthlyBudget saved = manageBudgetUseCase.setMonthlyBudget(
                authentication.getName(), parsedMonth, request.limitAmountPen()
        );
        return ResponseEntity.ok(BudgetResponse.fromDomain(saved));
    }

    @GetMapping("/{yearMonth}")
    @Operation(summary = "Get the configured spending limit for YYYY-MM")
    public ResponseEntity<BudgetResponse> getMonthlyBudget(
            Authentication authentication,
            @PathVariable String yearMonth
    ) {
        YearMonth parsedMonth = YearMonth.parse(yearMonth);
        return manageBudgetUseCase.getMonthlyBudget(authentication.getName(), parsedMonth)
                .map(budget -> ResponseEntity.ok(BudgetResponse.fromDomain(budget)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
