package com.microexpense.tracker.application.port.in;

import com.microexpense.tracker.domain.model.UserAccount;

import java.nio.file.Path;
import java.time.YearMonth;

public interface ExportReportUseCase {

    byte[] exportMonthlyReportBytes(String userId, YearMonth targetMonth);

    Path exportMonthlyReportToFile(String userId, YearMonth targetMonth, Path outputFile);

    default byte[] exportMonthlyReportBytes(YearMonth targetMonth) {
        return exportMonthlyReportBytes(UserAccount.DEFAULT_LOCAL_USER_ID, targetMonth);
    }

    default Path exportMonthlyReportToFile(YearMonth targetMonth, Path outputFile) {
        return exportMonthlyReportToFile(UserAccount.DEFAULT_LOCAL_USER_ID, targetMonth, outputFile);
    }
}
