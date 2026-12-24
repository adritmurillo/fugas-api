package com.microexpense.tracker.infrastructure.adapter.in.web;

import com.microexpense.tracker.application.dto.CreateSavingsGoalCommand;
import com.microexpense.tracker.application.dto.SavingsGoalProgress;
import com.microexpense.tracker.application.port.in.ManageSavingsGoalsUseCase;
import com.microexpense.tracker.domain.model.SavingsGoal;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.CreateSavingsGoalRequest;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.GoalAmountRequest;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.SavingsGoalResponse;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/goals")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Savings Goals", description = "Manage savings envelopes and micro-expense redirection estimates")
public class SavingsGoalController {

    private final ManageSavingsGoalsUseCase manageSavingsGoalsUseCase;

    public SavingsGoalController(ManageSavingsGoalsUseCase manageSavingsGoalsUseCase) {
        this.manageSavingsGoalsUseCase = manageSavingsGoalsUseCase;
    }

    @PostMapping
    @Operation(summary = "Create a new savings goal / envelope")
    public ResponseEntity<SavingsGoalResponse> createGoal(
            Authentication authentication,
            @Valid @RequestBody CreateSavingsGoalRequest request
    ) {
        SavingsGoal created = manageSavingsGoalsUseCase.createGoal(
                authentication.getName(),
                new CreateSavingsGoalCommand(request.name(), request.targetAmountPen(), request.targetDate())
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(SavingsGoalResponse.fromDomain(created));
    }

    @GetMapping
    @Operation(summary = "List all savings goals owned by the authenticated user")
    public List<SavingsGoalProgress> listGoals(Authentication authentication) {
        return manageSavingsGoalsUseCase.listGoalsWithImpact(authentication.getName());
    }

    @PostMapping("/{id}/contribute")
    @Operation(summary = "Add funds (PEN) to a savings goal")
    public ResponseEntity<SavingsGoalResponse> contribute(
            Authentication authentication,
            @PathVariable String id,
            @Valid @RequestBody GoalAmountRequest request
    ) {
        SavingsGoal updated = manageSavingsGoalsUseCase.contributeToGoal(
                authentication.getName(), id, request.amountPen()
        );
        return ResponseEntity.ok(SavingsGoalResponse.fromDomain(updated));
    }

    @PostMapping("/{id}/withdraw")
    @Operation(summary = "Withdraw funds (PEN) from a savings goal without allowing negative balances")
    public ResponseEntity<SavingsGoalResponse> withdraw(
            Authentication authentication,
            @PathVariable String id,
            @Valid @RequestBody GoalAmountRequest request
    ) {
        SavingsGoal updated = manageSavingsGoalsUseCase.withdrawFromGoal(
                authentication.getName(), id, request.amountPen()
        );
        return ResponseEntity.ok(SavingsGoalResponse.fromDomain(updated));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a savings goal owned by the authenticated user")
    public ResponseEntity<Void> deleteGoal(Authentication authentication, @PathVariable String id) {
        boolean deleted = manageSavingsGoalsUseCase.deleteGoal(authentication.getName(), id);
        return deleted ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }
}
