package com.microexpense.tracker.infrastructure.adapter.out.persistence.csv;

import com.microexpense.tracker.application.port.out.BudgetRepositoryPort;
import com.microexpense.tracker.domain.model.MonthlyBudget;
import com.microexpense.tracker.domain.model.UserAccount;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

public class CsvBudgetPersistenceAdapter implements BudgetRepositoryPort {

    private static final List<String> V3_HEADERS = List.of("user_id", "year_month", "limit_amount");
    private static final List<String> LEGACY_HEADERS = List.of("year_month", "limit_amount");
    private static final String HEADER_LINE = CsvCodec.formatRow(V3_HEADERS);

    private final Path csvFilePath;

    public CsvBudgetPersistenceAdapter(Path csvFilePath) {
        this.csvFilePath = Objects.requireNonNull(csvFilePath, "Budgets CSV path must not be null.");
        CsvCodec.ensureFileInitialized(this.csvFilePath, HEADER_LINE);
    }

    @Override
    public Optional<MonthlyBudget> findByUserIdAndMonth(String userId, YearMonth yearMonth) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(yearMonth, "YearMonth must not be null.");
        return Optional.ofNullable(loadAllByKey().get(compositeKey(validUserId, yearMonth)));
    }

    @Override
    public void save(MonthlyBudget budget) {
        Objects.requireNonNull(budget, "MonthlyBudget must not be null.");
        Map<String, MonthlyBudget> budgets = loadAllByKey();
        budgets.put(compositeKey(budget.userId(), budget.yearMonth()), budget);
        persistAll(budgets);
    }

    @Override
    public void deleteAllByUserId(String userId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Map<String, MonthlyBudget> budgets = loadAllByKey();
        if (budgets.values().removeIf(b -> b.userId().equals(validUserId))) {
            persistAll(budgets);
        }
    }

    private Map<String, MonthlyBudget> loadAllByKey() {
        String content = readFileContent();
        List<List<String>> rows = CsvCodec.parseRecords(content);
        Map<String, MonthlyBudget> budgets = new TreeMap<>();
        if (rows.isEmpty()) {
            return budgets;
        }
        boolean hasUserId;
        if (V3_HEADERS.equals(rows.get(0))) {
            hasUserId = true;
        } else if (LEGACY_HEADERS.equals(rows.get(0))) {
            hasUserId = false;
        } else {
            throw new StorageException("Invalid budgets CSV header in " + csvFilePath);
        }

        for (int i = 1; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            try {
                String userId = hasUserId ? row.get(0).trim() : UserAccount.DEFAULT_LOCAL_USER_ID;
                YearMonth ym = YearMonth.parse(row.get(hasUserId ? 1 : 0).trim());
                BigDecimal limit = new BigDecimal(row.get(hasUserId ? 2 : 1).trim());
                MonthlyBudget budget = MonthlyBudget.pen(userId, ym, limit);
                budgets.put(compositeKey(userId, ym), budget);
            } catch (RuntimeException e) {
                throw new StorageException("Corrupt budget record at row " + (i + 1) + ": " + e.getMessage(), e);
            }
        }
        return budgets;
    }

    private String compositeKey(String userId, YearMonth yearMonth) {
        return userId + "|" + yearMonth;
    }

    private String readFileContent() {
        try {
            return Files.readString(csvFilePath, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new StorageException("Failed to read budgets file: " + csvFilePath, e);
        }
    }

    private void persistAll(Map<String, MonthlyBudget> budgets) {
        StringBuilder builder = new StringBuilder();
        builder.append(HEADER_LINE).append(System.lineSeparator());
        for (MonthlyBudget budget : budgets.values()) {
            builder.append(CsvCodec.formatRow(List.of(
                    budget.userId(),
                    budget.yearMonth().toString(),
                    budget.limitAmount().toPlainString()
            ))).append(System.lineSeparator());
        }
        CsvCodec.writeAtomically(csvFilePath, builder.toString());
    }
}
