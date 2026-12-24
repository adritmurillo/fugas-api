package com.microexpense.tracker.application.port.out;

import com.microexpense.tracker.application.dto.MonthlySummary;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.Income;

import java.nio.file.Path;
import java.time.YearMonth;
import java.util.List;

/**
 * Outbound port for exporting monthly financial reports to Excel-safe formats (UTF-8 BOM + formula-injection safe).
 */
public interface ReportExporterPort {

    byte[] renderExcelSafeCsv(
            YearMonth targetMonth,
            MonthlySummary summary,
            List<Expense> monthExpenses,
            List<Income> monthIncomes
    );

    Path exportMonthlyReport(
            YearMonth targetMonth,
            MonthlySummary summary,
            List<Expense> monthExpenses,
            List<Income> monthIncomes,
            Path outputFile
    );
}
