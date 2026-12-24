package com.microexpense.tracker.infrastructure.adapter.in.web;

import com.microexpense.tracker.application.dto.SyncPullResponse;
import com.microexpense.tracker.application.dto.SyncPushCommand;
import com.microexpense.tracker.application.dto.SyncPushResult;
import com.microexpense.tracker.application.port.in.SyncOfflineDataUseCase;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.ExpenseResponse;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.IncomeResponse;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.SavingsGoalResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/sync")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Offline-First Mobile Sync", description = "Idempotent batch push with client UUIDs and incremental delta pull with tombstones")
public class OfflineSyncController {

    private final SyncOfflineDataUseCase syncOfflineDataUseCase;

    public OfflineSyncController(SyncOfflineDataUseCase syncOfflineDataUseCase) {
        this.syncOfflineDataUseCase = syncOfflineDataUseCase;
    }

    @PostMapping("/push")
    @Operation(summary = "Push offline client mutations (upserts and soft-deletes) idempotently using client UUIDs")
    public ResponseEntity<SyncPushResult> pushOfflineChanges(
            Authentication authentication,
            @RequestBody SyncPushCommand command
    ) {
        return ResponseEntity.ok(syncOfflineDataUseCase.pushOfflineChanges(authentication.getName(), command));
    }

    @GetMapping("/pull")
    @Operation(summary = "Pull incremental changes and deletion tombstones modified since the last serverTimestamp cursor")
    public ResponseEntity<SyncPullHttpResponse> pullChanges(
            Authentication authentication,
            @RequestParam(required = false) String since
    ) {
        Instant cursor = (since == null || since.isBlank()) ? Instant.EPOCH : Instant.parse(since.trim());
        SyncPullResponse delta = syncOfflineDataUseCase.pullChangesSince(authentication.getName(), cursor);

        SyncPullHttpResponse response = new SyncPullHttpResponse(
                delta.serverTimestamp(),
                delta.upsertedExpenses().stream().map(ExpenseResponse::fromDomain).toList(),
                delta.deletedExpenseIds(),
                delta.upsertedIncomes().stream().map(IncomeResponse::fromDomain).toList(),
                delta.deletedIncomeIds(),
                delta.upsertedGoals().stream().map(SavingsGoalResponse::fromDomain).toList(),
                delta.deletedGoalIds()
        );
        return ResponseEntity.ok(response);
    }

    public record SyncPullHttpResponse(
            Instant serverTimestamp,
            List<ExpenseResponse> upsertedExpenses,
            List<String> deletedExpenseIds,
            List<IncomeResponse> upsertedIncomes,
            List<String> deletedIncomeIds,
            List<SavingsGoalResponse> upsertedGoals,
            List<String> deletedGoalIds
    ) {
    }
}
