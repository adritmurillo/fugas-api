package com.microexpense.tracker;

import com.microexpense.tracker.application.port.in.AuthenticateUserUseCase;
import com.microexpense.tracker.application.port.in.DetectSubscriptionsUseCase;
import com.microexpense.tracker.application.port.in.ExportReportUseCase;
import com.microexpense.tracker.application.port.in.GetAnalyticsUseCase;
import com.microexpense.tracker.application.port.in.ImportStatementUseCase;
import com.microexpense.tracker.application.port.in.IngestMobileNotificationUseCase;
import com.microexpense.tracker.application.port.in.ManageBudgetUseCase;
import com.microexpense.tracker.application.port.in.ManageExpensesUseCase;
import com.microexpense.tracker.application.port.in.ManageIncomesUseCase;
import com.microexpense.tracker.application.port.in.ManageSavingsGoalsUseCase;
import com.microexpense.tracker.application.port.in.SyncOfflineDataUseCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@ActiveProfiles("csv")
class MicroExpenseTrackerApplicationTests {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void overrideStorageDirectory(DynamicPropertyRegistry registry) {
        registry.add("tracker.storage.data-dir", () -> tempDir.resolve("data").toString());
    }

    @Autowired private AuthenticateUserUseCase authenticateUserUseCase;
    @Autowired private ManageBudgetUseCase manageBudgetUseCase;
    @Autowired private ManageExpensesUseCase manageExpensesUseCase;
    @Autowired private ManageIncomesUseCase manageIncomesUseCase;
    @Autowired private GetAnalyticsUseCase getAnalyticsUseCase;
    @Autowired private ManageSavingsGoalsUseCase manageSavingsGoalsUseCase;
    @Autowired private ImportStatementUseCase importStatementUseCase;
    @Autowired private DetectSubscriptionsUseCase detectSubscriptionsUseCase;
    @Autowired private ExportReportUseCase exportReportUseCase;
    @Autowired private SyncOfflineDataUseCase syncOfflineDataUseCase;
    @Autowired private IngestMobileNotificationUseCase ingestMobileNotificationUseCase;

    @Test
    void contextLoadsAndWiresAllElevenInboundUseCasePorts() {
        assertNotNull(authenticateUserUseCase);
        assertNotNull(manageBudgetUseCase);
        assertNotNull(manageExpensesUseCase);
        assertNotNull(manageIncomesUseCase);
        assertNotNull(getAnalyticsUseCase);
        assertNotNull(manageSavingsGoalsUseCase);
        assertNotNull(importStatementUseCase);
        assertNotNull(detectSubscriptionsUseCase);
        assertNotNull(exportReportUseCase);
        assertNotNull(syncOfflineDataUseCase);
        assertNotNull(ingestMobileNotificationUseCase);
    }
}
