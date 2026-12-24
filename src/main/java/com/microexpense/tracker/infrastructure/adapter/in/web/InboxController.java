package com.microexpense.tracker.infrastructure.adapter.in.web;

import com.microexpense.tracker.application.dto.ConfirmInboxBatchCommand;
import com.microexpense.tracker.application.dto.ConfirmInboxBatchResult;
import com.microexpense.tracker.application.dto.ConfirmPendingTransactionCommand;
import com.microexpense.tracker.application.dto.CreatePendingTransactionCommand;
import com.microexpense.tracker.application.dto.IngestMobileNotificationCommand;
import com.microexpense.tracker.application.dto.NotificationIngestResult;
import com.microexpense.tracker.application.port.in.ManageInboxUseCase;
import com.microexpense.tracker.domain.model.PendingTransaction;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.ConfirmInboxBatchRequest;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.ConfirmPendingRequest;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.CreatePendingRequest;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.IngestNotificationRequest;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.PendingTransactionResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/inbox")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Pending Review Inbox", description = "Auto-detected transactions (Apple Pay, bank emails, notifications) awaiting 1-tap confirmation")
public class InboxController {

    private final ManageInboxUseCase manageInboxUseCase;

    public InboxController(ManageInboxUseCase manageInboxUseCase) {
        this.manageInboxUseCase = manageInboxUseCase;
    }

    @GetMapping
    @Operation(summary = "List all pending transactions awaiting user confirmation")
    public List<PendingTransactionResponse> listPending(Authentication authentication) {
        return manageInboxUseCase.listPending(authentication.getName()).stream()
                .map(PendingTransactionResponse::fromDomain)
                .toList();
    }

    @PostMapping
    @Transactional
    @Operation(summary = "Enqueue an auto-detected transaction (Apple Pay, Shortcut, webhook) into the 'Por confirmar' Inbox")
    public ResponseEntity<PendingTransactionResponse> enqueuePending(
            Authentication authentication,
            @Valid @RequestBody CreatePendingRequest request
    ) {
        PendingTransaction created = manageInboxUseCase.enqueuePending(
                authentication.getName(),
                new CreatePendingTransactionCommand(
                        request.entryKind(),
                        request.date(),
                        request.amount(),
                        request.currency(),
                        request.exchangeRateToPen(),
                        request.expenseCategory(),
                        request.expenseNature(),
                        request.incomeCategory(),
                        request.description(),
                        request.sourceChannel(),
                        request.externalHash()
                )
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(PendingTransactionResponse.fromDomain(created));
    }

    @PostMapping("/notifications")
    @Transactional
    @Operation(summary = "Parse a Yape/Plin/bank email or mobile notification and queue it into the 'Por confirmar' Inbox")
    public ResponseEntity<NotificationIngestResult> enqueueFromNotification(
            Authentication authentication,
            @Valid @RequestBody IngestNotificationRequest request
    ) {
        NotificationIngestResult result = manageInboxUseCase.enqueueFromNotification(
                authentication.getName(),
                new IngestMobileNotificationCommand(
                        request.appPackage(),
                        request.title(),
                        request.body(),
                        request.receivedAt(),
                        request.notificationId(),
                        request.defaultUsdExchangeRate()
                )
        );
        return ResponseEntity.ok(result);
    }

    @PostMapping("/{id}/confirm")
    @Transactional
    @Operation(summary = "Confirm a pending item into expenses/incomes and optionally auto-learn its merchant rule")
    public ResponseEntity<Map<String, String>> confirmPending(
            Authentication authentication,
            @PathVariable("id") String pendingId,
            @Valid @RequestBody(required = false) ConfirmPendingRequest request
    ) {
        ConfirmPendingTransactionCommand command = (request == null)
                ? new ConfirmPendingTransactionCommand(null, null, null, null, null, null, true)
                : new ConfirmPendingTransactionCommand(
                        request.entryKind(),
                        request.date(),
                        request.expenseCategory(),
                        request.expenseNature(),
                        request.incomeCategory(),
                        request.description(),
                        request.rememberRule() == null || request.rememberRule()
                );
        String createdTransactionId = manageInboxUseCase.confirmPending(authentication.getName(), pendingId, command);
        return ResponseEntity.ok(Map.of("transactionId", createdTransactionId));
    }

    @PostMapping("/confirm-batch")
    @Transactional
    @Operation(summary = "Confirm checked pending items and dismiss unchecked ones in a single atomic batch")
    public ResponseEntity<ConfirmInboxBatchResult> confirmBatch(
            Authentication authentication,
            @Valid @RequestBody ConfirmInboxBatchRequest request
    ) {
        List<ConfirmInboxBatchCommand.Item> items = (request.itemsToConfirm() == null)
                ? List.of()
                : request.itemsToConfirm().stream()
                    .map(i -> new ConfirmInboxBatchCommand.Item(
                            i.pendingId(),
                            i.entryKind(),
                            i.date(),
                            i.expenseCategory(),
                            i.expenseNature(),
                            i.incomeCategory(),
                            i.description()
                    ))
                    .toList();
        ConfirmInboxBatchResult result = manageInboxUseCase.confirmBatch(
                authentication.getName(),
                new ConfirmInboxBatchCommand(
                        items,
                        request.idsToDismiss() == null ? List.of() : request.idsToDismiss(),
                        request.rememberRules() == null || request.rememberRules()
                )
        );
        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/{id}")
    @Transactional
    @Operation(summary = "Dismiss a pending item without saving it to expenses/incomes")
    public ResponseEntity<Void> dismissPending(
            Authentication authentication,
            @PathVariable("id") String pendingId
    ) {
        boolean dismissed = manageInboxUseCase.dismissPending(authentication.getName(), pendingId);
        return dismissed ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }
}
