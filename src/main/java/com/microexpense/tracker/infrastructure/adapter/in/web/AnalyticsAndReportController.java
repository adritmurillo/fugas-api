package com.microexpense.tracker.infrastructure.adapter.in.web;

import com.microexpense.tracker.application.dto.CategoryBreakdown;
import com.microexpense.tracker.application.dto.DetectedSubscription;
import com.microexpense.tracker.application.dto.MonthlySummary;
import com.microexpense.tracker.application.port.in.DetectSubscriptionsUseCase;
import com.microexpense.tracker.application.port.in.ExportReportUseCase;
import com.microexpense.tracker.application.port.in.GetAnalyticsUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Analytics, Subscriptions & Exports", description = "Monthly cashflow summary, category breakdown, subscription alerts, and Excel-safe report exports")
public class AnalyticsAndReportController {

    private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final GetAnalyticsUseCase getAnalyticsUseCase;
    private final DetectSubscriptionsUseCase detectSubscriptionsUseCase;
    private final ExportReportUseCase exportReportUseCase;

    public AnalyticsAndReportController(
            GetAnalyticsUseCase getAnalyticsUseCase,
            DetectSubscriptionsUseCase detectSubscriptionsUseCase,
            ExportReportUseCase exportReportUseCase
    ) {
        this.getAnalyticsUseCase = getAnalyticsUseCase;
        this.detectSubscriptionsUseCase = detectSubscriptionsUseCase;
        this.exportReportUseCase = exportReportUseCase;
    }

    @GetMapping("/analytics/summary")
    @Operation(summary = "Get monthly cashflow, discretionary budget pacing, and micro-expense share")
    public MonthlySummary getMonthlySummary(
            Authentication authentication,
            @RequestParam(required = false) String month
    ) {
        YearMonth targetMonth = (month == null || month.isBlank())
                ? getAnalyticsUseCase.getCurrentMonth()
                : YearMonth.parse(month.trim());
        return getAnalyticsUseCase.getMonthlySummary(authentication.getName(), targetMonth);
    }

    @GetMapping("/analytics/categories")
    @Operation(summary = "Get expense category breakdown sorted highest to lowest")
    public List<CategoryBreakdown> getCategoryBreakdown(
            Authentication authentication,
            @RequestParam(required = false) String month
    ) {
        YearMonth targetMonth = (month == null || month.isBlank())
                ? getAnalyticsUseCase.getCurrentMonth()
                : YearMonth.parse(month.trim());
        return getAnalyticsUseCase.getCategoryBreakdown(authentication.getName(), targetMonth);
    }

    @GetMapping("/subscriptions/detected")
    @Operation(summary = "Detect active recurring monthly subscriptions for the authenticated user")
    public List<DetectedSubscription> detectActiveSubscriptions(Authentication authentication) {
        return detectSubscriptionsUseCase.detectActiveSubscriptions(authentication.getName());
    }

    @GetMapping("/reports/{yearMonth}/export")
    @Operation(summary = "Download an Excel-safe CSV report (UTF-8 BOM + OWASP formula-injection safe)")
    public ResponseEntity<byte[]> exportMonthlyReport(
            Authentication authentication,
            @PathVariable String yearMonth
    ) {
        YearMonth targetMonth = YearMonth.parse(yearMonth);
        byte[] csvBytes = exportReportUseCase.exportMonthlyReportBytes(authentication.getName(), targetMonth);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(TEXT_CSV_UTF8);
        headers.setContentDisposition(
                ContentDisposition.attachment()
                        .filename("financial-report-" + targetMonth + ".csv")
                        .build()
        );
        return ResponseEntity.ok().headers(headers).body(csvBytes);
    }
}
