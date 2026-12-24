package com.microexpense.tracker.infrastructure.adapter.out.persistence.csv;

import com.microexpense.tracker.application.dto.SyncDelta;
import com.microexpense.tracker.application.port.out.IncomeRepositoryPort;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.Income;
import com.microexpense.tracker.domain.model.IncomeCategory;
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

public class CsvIncomePersistenceAdapter implements IncomeRepositoryPort {

    private static final List<String> V3_HEADERS = List.of(
            "id", "user_id", "date", "amount", "currency", "exchange_rate_to_pen",
            "base_amount_pen", "category", "description", "source", "external_hash"
    );
    private static final List<String> V2_2_HEADERS = List.of(
            "id", "date", "amount", "currency", "exchange_rate_to_pen",
            "base_amount_pen", "category", "description", "source", "external_hash"
    );
    private static final String HEADER_LINE = CsvCodec.formatRow(V3_HEADERS);

    private final Path csvFilePath;
    private final Map<String, Instant> updatedAtByKey = new ConcurrentHashMap<>();
    private final Map<String, Instant> deletedAtByKey = new ConcurrentHashMap<>();

    public CsvIncomePersistenceAdapter(Path csvFilePath) {
        this.csvFilePath = Objects.requireNonNull(csvFilePath, "Incomes CSV path must not be null.");
        CsvCodec.ensureFileInitialized(this.csvFilePath, HEADER_LINE);
    }

    @Override
    public List<Income> findAllByUserId(String userId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        return readAllIncomes().stream()
                .filter(income -> income.userId().equals(validUserId))
                .toList();
    }

    @Override
    public void save(Income income) {
        Objects.requireNonNull(income, "Income must not be null.");
        saveAll(List.of(income));
    }

    @Override
    public void saveAll(List<Income> incomesToAppend) {
        Objects.requireNonNull(incomesToAppend, "Incomes batch must not be null.");
        if (incomesToAppend.isEmpty()) {
            return;
        }

        List<Income> existing = new ArrayList<>(readAllIncomes());
        Set<String> existingIds = new HashSet<>(existing.size());
        Set<String> existingScopedHashes = new HashSet<>();
        for (Income current : existing) {
            existingIds.add(current.id());
            if (current.externalHash() != null) {
                existingScopedHashes.add(current.userId() + "|" + current.externalHash());
            }
        }

        for (Income candidate : incomesToAppend) {
            Objects.requireNonNull(candidate, "Income item must not be null.");
            if (!existingIds.add(candidate.id())) {
                throw new StorageException("Duplicate income ID detected: " + candidate.id());
            }
            if (candidate.externalHash() != null
                    && !existingScopedHashes.add(candidate.userId() + "|" + candidate.externalHash())) {
                throw new StorageException("Duplicate income external hash detected for user: " + candidate.userId());
            }
            existing.add(candidate);
            String key = candidate.userId() + "|" + candidate.id();
            updatedAtByKey.put(key, Instant.now());
            deletedAtByKey.remove(key);
        }
        persistAll(existing);
    }

    @Override
    public void upsertForSync(Income income) {
        Objects.requireNonNull(income, "Income must not be null.");
        List<Income> existing = new ArrayList<>(readAllIncomes());
        for (int i = 0; i < existing.size(); i++) {
            Income current = existing.get(i);
            if (current.id().equals(income.id())) {
                if (!current.userId().equals(income.userId())) {
                    throw new DomainValidationException("Income sync ID belongs to another account.");
                }
                existing.set(i, income);
                String key = income.userId() + "|" + income.id();
                updatedAtByKey.put(key, Instant.now());
                deletedAtByKey.remove(key);
                persistAll(existing);
                return;
            }
        }
        existing.add(income);
        String key = income.userId() + "|" + income.id();
        updatedAtByKey.put(key, Instant.now());
        deletedAtByKey.remove(key);
        persistAll(existing);
    }

    @Override
    public SyncDelta<Income> findSyncDeltaSince(String userId, Instant since) {
        String validUserId = UserAccount.requireValidUserId(userId);
        List<Income> upserted = new ArrayList<>();
        for (Income income : findAllByUserId(validUserId)) {
            Instant updated = updatedAtByKey.getOrDefault(validUserId + "|" + income.id(), Instant.EPOCH);
            if (!updated.isBefore(since) || since.equals(Instant.EPOCH)) {
                upserted.add(income);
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
        for (Income income : readAllIncomes()) {
            if (income.userId().equals(validUserId)
                    && income.externalHash() != null
                    && candidateHashes.contains(income.externalHash())) {
                matches.add(income.externalHash());
            }
        }
        return Set.copyOf(matches);
    }

    @Override
    public boolean deleteByIdAndUserId(String incomeId, String userId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        if (incomeId == null || incomeId.trim().isEmpty()) {
            throw new IllegalArgumentException("Income ID must not be blank.");
        }
        List<Income> existing = new ArrayList<>(readAllIncomes());
        boolean removed = existing.removeIf(i -> i.id().equals(incomeId) && i.userId().equals(validUserId));
        if (!removed) {
            return false;
        }
        Instant now = Instant.now();
        String key = validUserId + "|" + incomeId;
        deletedAtByKey.put(key, now);
        updatedAtByKey.put(key, now);
        persistAll(existing);
        return true;
    }

    @Override
    public void deleteAllByUserId(String userId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        List<Income> existing = new ArrayList<>(readAllIncomes());
        String prefix = validUserId + "|";
        updatedAtByKey.keySet().removeIf(k -> k.startsWith(prefix));
        deletedAtByKey.keySet().removeIf(k -> k.startsWith(prefix));
        if (existing.removeIf(i -> i.userId().equals(validUserId))) {
            persistAll(existing);
        }
    }

    private List<Income> readAllIncomes() {
        String content = readFileContent();
        List<List<String>> rows = CsvCodec.parseRecords(content);
        if (rows.isEmpty()) {
            return List.of();
        }
        boolean hasUserId;
        if (V3_HEADERS.equals(rows.get(0))) {
            hasUserId = true;
        } else if (V2_2_HEADERS.equals(rows.get(0))) {
            hasUserId = false;
        } else {
            throw new StorageException("Invalid incomes CSV header in " + csvFilePath);
        }

        List<Income> incomes = new ArrayList<>(Math.max(0, rows.size() - 1));
        for (int i = 1; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            int offset = hasUserId ? 1 : 0;
            if (row.size() != (hasUserId ? V3_HEADERS.size() : V2_2_HEADERS.size())) {
                throw new StorageException("Corrupt income record at row " + (i + 1));
            }
            String userId = hasUserId ? row.get(1) : UserAccount.DEFAULT_LOCAL_USER_ID;
            incomes.add(Income.reconstitute(
                    row.get(0), userId, LocalDate.parse(row.get(1 + offset).trim()),
                    Money.of(new BigDecimal(row.get(2 + offset).trim()), CurrencyCode.fromStorageValue(row.get(3 + offset))),
                    new BigDecimal(row.get(4 + offset).trim()),
                    Money.pen(new BigDecimal(row.get(5 + offset).trim())),
                    IncomeCategory.fromStorageValue(row.get(6 + offset)),
                    row.get(7 + offset),
                    TransactionSource.fromStorageValue(row.get(8 + offset)),
                    row.get(9 + offset)
            ));
        }
        return List.copyOf(incomes);
    }

    private String readFileContent() {
        try {
            return Files.readString(csvFilePath, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new StorageException("Failed to read incomes file: " + csvFilePath, e);
        }
    }

    private void persistAll(List<Income> incomes) {
        StringBuilder builder = new StringBuilder();
        builder.append(HEADER_LINE).append(System.lineSeparator());
        for (Income income : incomes) {
            builder.append(CsvCodec.formatRow(List.of(
                    income.id(),
                    income.userId(),
                    income.date().toString(),
                    income.originalAmount().amount().toPlainString(),
                    income.originalAmount().currency().name(),
                    income.exchangeRateToPen().toPlainString(),
                    income.baseAmountPen().amount().toPlainString(),
                    income.category().name(),
                    income.description(),
                    income.source().name(),
                    income.externalHash() == null ? "" : income.externalHash()
            ))).append(System.lineSeparator());
        }
        CsvCodec.writeAtomically(csvFilePath, builder.toString());
    }
}
