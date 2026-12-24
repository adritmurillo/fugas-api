package com.microexpense.tracker.infrastructure.adapter.in.web;

import com.microexpense.tracker.application.dto.IngestMobileNotificationCommand;
import com.microexpense.tracker.application.dto.NotificationIngestResult;
import com.microexpense.tracker.application.dto.StatementImportResult;
import com.microexpense.tracker.application.port.in.ImportStatementUseCase;
import com.microexpense.tracker.application.port.in.IngestMobileNotificationUseCase;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.model.TransactionSource;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.IngestNotificationRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/v1/imports")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Statement & Notification Imports", description = "Idempotent SHA-256 CSV imports and real-time Yape/Plin/bank mobile notification capture")
public class StatementImportController {

    private final ImportStatementUseCase importStatementUseCase;
    private final IngestMobileNotificationUseCase ingestMobileNotificationUseCase;

    public StatementImportController(
            ImportStatementUseCase importStatementUseCase,
            IngestMobileNotificationUseCase ingestMobileNotificationUseCase
    ) {
        this.importStatementUseCase = importStatementUseCase;
        this.ingestMobileNotificationUseCase = ingestMobileNotificationUseCase;
    }

    @PostMapping(value = "/csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload a Yape or bank CSV statement (idempotent, tenant-isolated, all-or-nothing validation)")
    public ResponseEntity<StatementImportResult> importCsvFile(
            Authentication authentication,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "source", defaultValue = "YAPE_IMPORT") TransactionSource source
    ) {
        if (file == null || file.isEmpty()) {
            throw new DomainValidationException("Uploaded CSV file must not be empty.");
        }
        try {
            String csvContent = new String(file.getBytes(), StandardCharsets.UTF_8);
            StatementImportResult result = importStatementUseCase.importCsvStatement(
                    authentication.getName(), csvContent, source
            );
            return ResponseEntity.ok(result);
        } catch (IOException e) {
            throw new DomainValidationException("Failed to read uploaded CSV file: " + e.getMessage());
        }
    }

    @PostMapping("/notifications")
    @Operation(summary = "Ingest a Yape/Plin/bank mobile push notification (auto-classifies, ignores ads/OTPs, deduplicates)")
    public ResponseEntity<NotificationIngestResult> ingestNotification(
            Authentication authentication,
            @Valid @RequestBody IngestNotificationRequest request
    ) {
        NotificationIngestResult result = ingestMobileNotificationUseCase.ingestNotification(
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
}
