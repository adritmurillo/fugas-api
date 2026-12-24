package com.microexpense.tracker.infrastructure.adapter.out.export;

import com.microexpense.tracker.application.dto.MonthlySummary;
import com.microexpense.tracker.application.port.out.ReportExporterPort;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.Income;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.CsvCodec;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;

/**
 * Outbound adapter generating Excel-compatible CSV reports with UTF-8 BOM and OWASP CSV formula-injection protection.
 */
public class ExcelSafeCsvExporterAdapter implements ReportExporterPort {

    private static final String UTF8_BOM = "\uFEFF";

    @Override
    public byte[] renderExcelSafeCsv(
            YearMonth targetMonth,
            MonthlySummary summary,
            List<Expense> monthExpenses,
            List<Income> monthIncomes
    ) {
        Objects.requireNonNull(targetMonth, "Target month must not be null.");
        Objects.requireNonNull(summary, "MonthlySummary must not be null.");
        Objects.requireNonNull(monthExpenses, "Expenses list must not be null.");
        Objects.requireNonNull(monthIncomes, "Incomes list must not be null.");

        StringBuilder sb = new StringBuilder();
        sb.append(UTF8_BOM);

        // Section 1: Executive Summary
        sb.append(CsvCodec.formatRow(List.of("MONTHLY SUMMARY", targetMonth.toString()))).append(System.lineSeparator());
        sb.append(CsvCodec.formatRow(List.of("Metric", "Amount (PEN)"))).append(System.lineSeparator());
        sb.append(CsvCodec.formatRow(List.of("Total Income", summary.totalIncome().toPlainString()))).append(System.lineSeparator());
        sb.append(CsvCodec.formatRow(List.of("Total Spent", summary.totalSpent().toPlainString()))).append(System.lineSeparator());
        sb.append(CsvCodec.formatRow(List.of("Fixed Bills", summary.fixedSpent().toPlainString()))).append(System.lineSeparator());
        sb.append(CsvCodec.formatRow(List.of("Regular Variable", summary.regularSpent().toPlainString()))).append(System.lineSeparator());
        sb.append(CsvCodec.formatRow(List.of("Micro-Expenses (Leaks)", summary.microSpent().toPlainString()))).append(System.lineSeparator());
        sb.append(CsvCodec.formatRow(List.of("Net Cashflow", summary.netCashFlow().toPlainString()))).append(System.lineSeparator());
        summary.budgetLimit().ifPresent(limit ->
                sb.append(CsvCodec.formatRow(List.of("Monthly Budget", limit.toPlainString()))).append(System.lineSeparator())
        );
        sb.append(System.lineSeparator());

        // Section 2: Detailed Cashflow Transactions
        sb.append(CsvCodec.formatRow(List.of(
                "Type", "ID", "Date", "Original Amount", "Currency",
                "Exchange Rate", "Base Amount (PEN)", "Category", "Nature", "Source", "Description"
        ))).append(System.lineSeparator());

        for (Income income : monthIncomes) {
            sb.append(CsvCodec.formatRow(List.of(
                    "INCOME",
                    sanitizeTextForExcel(income.id()),
                    income.date().toString(),
                    income.originalAmount().amount().toPlainString(),
                    income.originalAmount().currency().name(),
                    income.exchangeRateToPen().toPlainString(),
                    income.baseAmountPen().amount().toPlainString(),
                    sanitizeTextForExcel(income.category().getDisplayName()),
                    "INFLOW",
                    sanitizeTextForExcel(income.source().getDisplayName()),
                    sanitizeTextForExcel(income.description())
            ))).append(System.lineSeparator());
        }

        for (Expense expense : monthExpenses) {
            sb.append(CsvCodec.formatRow(List.of(
                    "EXPENSE",
                    sanitizeTextForExcel(expense.id()),
                    expense.date().toString(),
                    expense.originalAmount().amount().toPlainString(),
                    expense.originalAmount().currency().name(),
                    expense.exchangeRateToPen().toPlainString(),
                    expense.baseAmountPen().amount().toPlainString(),
                    sanitizeTextForExcel(expense.category().getDisplayName()),
                    sanitizeTextForExcel(expense.nature().getDisplayName()),
                    sanitizeTextForExcel(expense.source().getDisplayName()),
                    sanitizeTextForExcel(expense.description())
            ))).append(System.lineSeparator());
        }

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public Path exportMonthlyReport(
            YearMonth targetMonth,
            MonthlySummary summary,
            List<Expense> monthExpenses,
            List<Income> monthIncomes,
            Path outputFile
    ) {
        Objects.requireNonNull(outputFile, "Output file path must not be null.");
        byte[] content = renderExcelSafeCsv(targetMonth, summary, monthExpenses, monthIncomes);
        CsvCodec.writeAtomically(outputFile, new String(content, StandardCharsets.UTF_8));
        return outputFile;
    }

    /**
     * Neutralizes spreadsheet formula injection (OWASP CSV Injection) on user-controlled text cells
     * while leaving numeric columns untouched so Excel SUM/AVERAGE functions keep working.
     */
    static String sanitizeTextForExcel(String rawText) {
        if (rawText == null || rawText.isEmpty()) {
            return "";
        }
        char first = rawText.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + rawText;
        }
        return rawText;
    }
}
