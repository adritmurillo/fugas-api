package com.microexpense.tracker.application.usecase;

import com.microexpense.tracker.application.dto.MonthlySummary;
import com.microexpense.tracker.application.port.in.ExportReportUseCase;
import com.microexpense.tracker.application.port.in.GetAnalyticsUseCase;
import com.microexpense.tracker.application.port.out.ExpenseRepositoryPort;
import com.microexpense.tracker.application.port.out.IncomeRepositoryPort;
import com.microexpense.tracker.application.port.out.ReportExporterPort;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.Income;
import com.microexpense.tracker.domain.model.UserAccount;

import java.nio.file.Path;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public class ReportExportApplicationService implements ExportReportUseCase {

    private final GetAnalyticsUseCase getAnalyticsUseCase;
    private final ExpenseRepositoryPort expenseRepositoryPort;
    private final IncomeRepositoryPort incomeRepositoryPort;
    private final ReportExporterPort reportExporterPort;

    public ReportExportApplicationService(
            GetAnalyticsUseCase getAnalyticsUseCase,
            ExpenseRepositoryPort expenseRepositoryPort,
            IncomeRepositoryPort incomeRepositoryPort,
            ReportExporterPort reportExporterPort
    ) {
        this.getAnalyticsUseCase = Objects.requireNonNull(getAnalyticsUseCase);
        this.expenseRepositoryPort = Objects.requireNonNull(expenseRepositoryPort);
        this.incomeRepositoryPort = Objects.requireNonNull(incomeRepositoryPort);
        this.reportExporterPort = Objects.requireNonNull(reportExporterPort);
    }

    @Override
    public byte[] exportMonthlyReportBytes(String userId, YearMonth targetMonth) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(targetMonth, "Target month must not be null.");
        MonthlySummary summary = getAnalyticsUseCase.getMonthlySummary(validUserId, targetMonth);
        return reportExporterPort.renderExcelSafeCsv(
                targetMonth, summary, filterMonthExpenses(validUserId, targetMonth), filterMonthIncomes(validUserId, targetMonth)
        );
    }

    @Override
    public Path exportMonthlyReportToFile(String userId, YearMonth targetMonth, Path outputFile) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(targetMonth, "Target month must not be null.");
        Objects.requireNonNull(outputFile, "Output file path must not be null.");
        MonthlySummary summary = getAnalyticsUseCase.getMonthlySummary(validUserId, targetMonth);
        return reportExporterPort.exportMonthlyReport(
                targetMonth, summary, filterMonthExpenses(validUserId, targetMonth), filterMonthIncomes(validUserId, targetMonth), outputFile
        );
    }

    private List<Expense> filterMonthExpenses(String userId, YearMonth targetMonth) {
        return expenseRepositoryPort.findAllByUserId(userId).stream()
                .filter(expense -> expense.isInMonth(targetMonth))
                .sorted(Comparator.comparing(Expense::date))
                .toList();
    }

    private List<Income> filterMonthIncomes(String userId, YearMonth targetMonth) {
        return incomeRepositoryPort.findAllByUserId(userId).stream()
                .filter(income -> income.isInMonth(targetMonth))
                .sorted(Comparator.comparing(Income::date))
                .toList();
    }
}
