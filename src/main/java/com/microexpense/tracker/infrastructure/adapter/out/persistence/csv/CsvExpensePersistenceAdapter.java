package com.microexpense.tracker.infrastructure.adapter.out.persistence.csv;

import com.microexpense.tracker.application.dto.SyncDelta;
import com.microexpense.tracker.application.port.out.ExpenseRepositoryPort;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.Money;
import com.microexpense.tracker.domain.model.TransactionSource;
import com.microexpense.tracker.domain.model.UserAccount;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tenant-isolated CSV persistence adapter implementing {@link ExpenseRepositoryPort}.
 * Writes V3 schema (with user_id) and reads V2.2 / V2.1 / V1 files transparently as {@code local-user}.
 */
public class CsvExpensePersistenceAdapter implements ExpenseRepositoryPort {

    private static final List<String> V3_HEADERS = List.of(
            "id", "user_id", "date", "amount", "currency", "exchange_rate_to_pen",
            "base_amount_pen", "category", "nature", "description", "source", "external_hash"
    );
    private static final List<String> V2_2_HEADERS = List.of(
            "id", "date", "amount", "currency", "exchange_rate_to_pen",
            "base_amount_pen", "category", "nature", "description", "source", "external_hash"
    );
    private static final List<String> V2_1_HEADERS = List.of(
            "id", "date", "amount", "currency", "exchange_rate_to_pen",
            "base_amount_pen", "category", "nature", "description"
    );
    private static final List<String> LEGACY_V1_HEADERS = List.of(
            "id", "date", "amount", "category", "is_micro_expense", "description"
    );
    private static final String HEADER_LINE = CsvCodec.formatRow(V3_HEADERS);

    private final Path csvFilePath;
    private final Map<String, Instant> updatedAtByKey = new ConcurrentHashMap<>();
    private final Map<String, Instant> deletedAtByKey = new ConcurrentHashMap<>();

    public CsvExpensePersistenceAdapter(Path csvFilePath) {
        this.csvFilePath = Objects.requireNonNull(csvFilePath, "Expenses CSV path must not be null.");
        CsvCodec.ensureFileInitialized(this.csvFilePath, HEADER_LINE);
    }

    @Override
    public List<Expense> findAllByUserId(String userId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        return readAllExpenses().stream()
                .filter(expense -> expense.userId().equals(validUserId))
                .toList();
    }

    @Override
    public void save(Expense expense) {
        Objects.requireNonNull(expense, "Expense must not be null.");
        saveAll(List.of(expense));
    }

    @Override
    public void saveAll(List<Expense> expensesToAppend) {
        Objects.requireNonNull(expensesToAppend, "Expenses batch must not be null.");
        if (expensesToAppend.isEmpty()) {
            return;
        }

        List<Expense> existing = new ArrayList<>(readAllExpenses());
        Set<String> existingIds = new HashSet<>(existing.size());
        Set<String> existingScopedHashes = new HashSet<>();
        for (Expense current : existing) {
            existingIds.add(current.id());
            if (current.externalHash() != null) {
                existingScopedHashes.add(current.userId() + "|" + current.externalHash());
            }
        }

        for (Expense candidate : expensesToAppend) {
            Objects.requireNonNull(candidate, "Expense item must not be null.");
            if (!existingIds.add(candidate.id())) {
                throw new StorageException("Duplicate expense ID detected: " + candidate.id());
            }
            if (candidate.externalHash() != null
                    && !existingScopedHashes.add(candidate.userId() + "|" + candidate.externalHash())) {
                throw new StorageException("Duplicate expense external hash detected for user: " + candidate.userId());
            }
            existing.add(candidate);
            String key = candidate.userId() + "|" + candidate.id();
            updatedAtByKey.put(key, Instant.now());
            deletedAtByKey.remove(key);
        }
        persistAll(existing);
    }

    @Override
    public void upsertForSync(Expense expense) {
        Objects.requireNonNull(expense, "Expense must not be null.");
        List<Expense> existing = new ArrayList<>(readAllExpenses());
        for (int i = 0; i < existing.size(); i++) {
            Expense current = existing.get(i);
            if (current.id().equals(expense.id())) {
                if (!current.userId().equals(expense.userId())) {
                    throw new DomainValidationException("Expense sync ID belongs to another account.");
                }
                existing.set(i, expense);
                String key = expense.userId() + "|" + expense.id();
                updatedAtByKey.put(key, Instant.now());
                deletedAtByKey.remove(key);
                persistAll(existing);
                return;
            }
        }
        existing.add(expense);
        String key = expense.userId() + "|" + expense.id();
        updatedAtByKey.put(key, Instant.now());
        deletedAtByKey.remove(key);
        persistAll(existing);
    }

    @Override
    public SyncDelta<Expense> findSyncDeltaSince(String userId, Instant since) {
        String validUserId = UserAccount.requireValidUserId(userId);
        List<Expense> upserted = new ArrayList<>();
        for (Expense expense : findAllByUserId(validUserId)) {
            Instant updated = updatedAtByKey.getOrDefault(validUserId + "|" + expense.id(), Instant.EPOCH);
            if (!updated.isBefore(since) || since.equals(Instant.EPOCH)) {
                upserted.add(expense);
            }
        }
        List<String> deletedIds = new ArrayList<>();
        String prefix = validUserId + "|";
        for (Map.Entry<String, Instant> entry : deletedAtByKey.entrySet()) {
            if (entry.getKey().startsWith(prefix) && !entry.getValue().isBefore(since)) {
                deletedIds.add(entry.getKey().substring(prefix.length()));
            }
        }
        return new SyncDelta<>(List.copyOf(upserted), List.copyOf(deletedIds));
    }

    @Override
    public Set<String> findExistingExternalHashes(String userId, Set<String> candidateHashes) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(candidateHashes, "Candidate hashes must not be null.");
        if (candidateHashes.isEmpty()) {
            return Set.of();
        }

        Set<String> matches = new HashSet<>();
        for (Expense expense : readAllExpenses()) {
            if (expense.userId().equals(validUserId)
                    && expense.externalHash() != null
                    && candidateHashes.contains(expense.externalHash())) {
                matches.add(expense.externalHash());
            }
        }
        return Set.copyOf(matches);
    }

    @Override
    public boolean deleteByIdAndUserId(String expenseId, String userId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        if (expenseId == null || expenseId.trim().isEmpty()) {
            throw new IllegalArgumentException("Expense ID must not be blank.");
        }

        List<Expense> existing = new ArrayList<>(readAllExpenses());
        boolean removed = existing.removeIf(e -> e.id().equals(expenseId) && e.userId().equals(validUserId));
        if (!removed) {
            return false;
        }
        Instant now = Instant.now();
        String key = validUserId + "|" + expenseId;
        deletedAtByKey.put(key, now);
        updatedAtByKey.put(key, now);
        persistAll(existing);
        return true;
    }

    @Override
    public void deleteAllByUserId(String userId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        List<Expense> existing = new ArrayList<>(readAllExpenses());
        String prefix = validUserId + "|";
        updatedAtByKey.keySet().removeIf(k -> k.startsWith(prefix));
        deletedAtByKey.keySet().removeIf(k -> k.startsWith(prefix));
        if (existing.removeIf(e -> e.userId().equals(validUserId))) {
            persistAll(existing);
        }
    }

    private List<Expense> readAllExpenses() {
        String content = readFileContent();
        List<List<String>> rows = CsvCodec.parseRecords(content);
        if (rows.isEmpty()) {
            return List.of();
        }

        SchemaVersion version = resolveSchemaVersion(rows.get(0));
        List<Expense> expenses = new ArrayList<>(Math.max(0, rows.size() - 1));
        for (int i = 1; i < rows.size(); i++) {
            int lineNumber = i + 1;
            expenses.add(switch (version) {
                case V3 -> parseV3Row(rows.get(i), lineNumber);
                case V2_2 -> parseV22Row(rows.get(i), lineNumber);
                case V2_1 -> parseV21Row(rows.get(i), lineNumber);
                case V1 -> parseLegacyV1Row(rows.get(i), lineNumber);
            });
        }
        return List.copyOf(expenses);
    }

    private SchemaVersion resolveSchemaVersion(List<String> headerRow) {
        if (V3_HEADERS.equals(headerRow)) return SchemaVersion.V3;
        if (V2_2_HEADERS.equals(headerRow)) return SchemaVersion.V2_2;
        if (V2_1_HEADERS.equals(headerRow)) return SchemaVersion.V2_1;
        if (LEGACY_V1_HEADERS.equals(headerRow)) return SchemaVersion.V1;
        throw new StorageException("Invalid expenses CSV header in " + csvFilePath + ". Expected: " + V3_HEADERS);
    }

    private String readFileContent() {
        try {
            return Files.readString(csvFilePath, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new StorageException("Failed to read expenses file: " + csvFilePath, e);
        }
    }

    private Expense parseV3Row(List<String> row, int lineNumber) {
        if (row.size() != V3_HEADERS.size()) {
            throw new StorageException("Corrupt expense record at row " + lineNumber);
        }
        try {
            return Expense.reconstitute(
                    row.get(0), row.get(1), LocalDate.parse(row.get(2).trim()),
                    Money.of(new BigDecimal(row.get(3).trim()), CurrencyCode.fromStorageValue(row.get(4))),
                    new BigDecimal(row.get(5).trim()),
                    Money.pen(new BigDecimal(row.get(6).trim())),
                    ExpenseCategory.fromStorageValue(row.get(7)),
                    ExpenseNature.fromStorageValue(row.get(8)),
                    row.get(9), TransactionSource.fromStorageValue(row.get(10)), row.get(11)
            );
        } catch (RuntimeException e) {
            throw new StorageException("Corrupt expense record at row " + lineNumber + ": " + e.getMessage(), e);
        }
    }

    private Expense parseV22Row(List<String> row, int lineNumber) {
        if (row.size() != V2_2_HEADERS.size()) {
            throw new StorageException("Corrupt expense record at row " + lineNumber);
        }
        try {
            return Expense.reconstitute(
                    row.get(0), UserAccount.DEFAULT_LOCAL_USER_ID, LocalDate.parse(row.get(1).trim()),
                    Money.of(new BigDecimal(row.get(2).trim()), CurrencyCode.fromStorageValue(row.get(3))),
                    new BigDecimal(row.get(4).trim()),
                    Money.pen(new BigDecimal(row.get(5).trim())),
                    ExpenseCategory.fromStorageValue(row.get(6)),
                    ExpenseNature.fromStorageValue(row.get(7)),
                    row.get(8), TransactionSource.fromStorageValue(row.get(9)), row.get(10)
            );
        } catch (RuntimeException e) {
            throw new StorageException("Corrupt expense record at row " + lineNumber + ": " + e.getMessage(), e);
        }
    }

    private Expense parseV21Row(List<String> row, int lineNumber) {
        if (row.size() != V2_1_HEADERS.size()) {
            throw new StorageException("Corrupt expense record at row " + lineNumber);
        }
        try {
            return Expense.reconstitute(
                    row.get(0), UserAccount.DEFAULT_LOCAL_USER_ID, LocalDate.parse(row.get(1).trim()),
                    Money.of(new BigDecimal(row.get(2).trim()), CurrencyCode.fromStorageValue(row.get(3))),
                    new BigDecimal(row.get(4).trim()),
                    Money.pen(new BigDecimal(row.get(5).trim())),
                    ExpenseCategory.fromStorageValue(row.get(6)),
                    ExpenseNature.fromStorageValue(row.get(7)),
                    row.get(8), TransactionSource.MANUAL, null
            );
        } catch (RuntimeException e) {
            throw new StorageException("Corrupt expense record at row " + lineNumber + ": " + e.getMessage(), e);
        }
    }

    private Expense parseLegacyV1Row(List<String> row, int lineNumber) {
        if (row.size() != LEGACY_V1_HEADERS.size()) {
            throw new StorageException("Corrupt legacy V1 expense record at row " + lineNumber);
        }
        try {
            Money penAmount = Money.pen(new BigDecimal(row.get(2).trim()));
            boolean isMicro = parseStrictBoolean(row.get(4), lineNumber);
            return Expense.reconstitute(
                    row.get(0), UserAccount.DEFAULT_LOCAL_USER_ID, LocalDate.parse(row.get(1).trim()),
                    penAmount, BigDecimal.ONE, penAmount,
                    ExpenseCategory.fromStorageValue(row.get(3)),
                    isMicro ? ExpenseNature.MICRO : ExpenseNature.REGULAR,
                    row.get(5), TransactionSource.MANUAL, null
            );
        } catch (StorageException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new StorageException("Corrupt legacy V1 expense record at row " + lineNumber + ": " + e.getMessage(), e);
        }
    }

    private boolean parseStrictBoolean(String rawValue, int lineNumber) {
        String normalized = rawValue.trim();
        if ("true".equalsIgnoreCase(normalized)) return true;
        if ("false".equalsIgnoreCase(normalized)) return false;
        throw new StorageException("Invalid boolean value '" + rawValue + "' at row " + lineNumber);
    }

    private void persistAll(List<Expense> expenses) {
        StringBuilder builder = new StringBuilder();
        builder.append(HEADER_LINE).append(System.lineSeparator());
        for (Expense expense : expenses) {
            builder.append(CsvCodec.formatRow(List.of(
                    expense.id(),
                    expense.userId(),
                    expense.date().toString(),
                    expense.originalAmount().amount().toPlainString(),
                    expense.originalAmount().currency().name(),
                    expense.exchangeRateToPen().toPlainString(),
                    expense.baseAmountPen().amount().toPlainString(),
                    expense.category().name(),
                    expense.nature().name(),
                    expense.description(),
                    expense.source().name(),
                    expense.externalHash() == null ? "" : expense.externalHash()
            ))).append(System.lineSeparator());
        }
        CsvCodec.writeAtomically(csvFilePath, builder.toString());
    }

    private enum SchemaVersion { V3, V2_2, V2_1, V1 }
}
