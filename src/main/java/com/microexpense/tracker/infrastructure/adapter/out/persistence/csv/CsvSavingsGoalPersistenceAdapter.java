package com.microexpense.tracker.infrastructure.adapter.out.persistence.csv;

import com.microexpense.tracker.application.dto.SyncDelta;
import com.microexpense.tracker.application.port.out.SavingsGoalRepositoryPort;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.model.SavingsGoal;
import com.microexpense.tracker.domain.model.UserAccount;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class CsvSavingsGoalPersistenceAdapter implements SavingsGoalRepositoryPort {

    private static final List<String> V3_HEADERS = List.of(
            "id", "user_id", "name", "target_amount_pen", "saved_amount_pen", "target_date"
    );
    private static final List<String> LEGACY_HEADERS = List.of(
            "id", "name", "target_amount_pen", "saved_amount_pen", "target_date"
    );
    private static final String HEADER_LINE = CsvCodec.formatRow(V3_HEADERS);

    private final Path csvFilePath;
    private final Map<String, Instant> updatedAtByKey = new ConcurrentHashMap<>();
    private final Map<String, Instant> deletedAtByKey = new ConcurrentHashMap<>();

    public CsvSavingsGoalPersistenceAdapter(Path csvFilePath) {
        this.csvFilePath = Objects.requireNonNull(csvFilePath, "Savings goals CSV path must not be null.");
        CsvCodec.ensureFileInitialized(this.csvFilePath, HEADER_LINE);
    }

    @Override
    public List<SavingsGoal> findAllByUserId(String userId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        return loadAllById().values().stream()
                .filter(goal -> goal.userId().equals(validUserId))
                .toList();
    }

    @Override
    public Optional<SavingsGoal> findByIdAndUserId(String goalId, String userId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(goalId, "Goal ID must not be null.");
        SavingsGoal goal = loadAllById().get(goalId);
        if (goal == null || !goal.userId().equals(validUserId)) {
            return Optional.empty();
        }
        return Optional.of(goal);
    }

    @Override
    public void save(SavingsGoal goal) {
        Objects.requireNonNull(goal, "SavingsGoal must not be null.");
        Map<String, SavingsGoal> goals = loadAllById();
        goals.put(goal.id(), goal);
        String key = goal.userId() + "|" + goal.id();
        updatedAtByKey.put(key, Instant.now());
        deletedAtByKey.remove(key);
        persistAll(new ArrayList<>(goals.values()));
    }

    @Override
    public void upsertForSync(SavingsGoal goal) {
        Objects.requireNonNull(goal, "SavingsGoal must not be null.");
        Map<String, SavingsGoal> goals = loadAllById();
        SavingsGoal existing = goals.get(goal.id());
        if (existing != null && !existing.userId().equals(goal.userId())) {
            throw new DomainValidationException("Savings goal sync ID belongs to another account.");
        }
        goals.put(goal.id(), goal);
        String key = goal.userId() + "|" + goal.id();
        updatedAtByKey.put(key, Instant.now());
        deletedAtByKey.remove(key);
        persistAll(new ArrayList<>(goals.values()));
    }

    @Override
    public SyncDelta<SavingsGoal> findSyncDeltaSince(String userId, Instant since) {
        String validUserId = UserAccount.requireValidUserId(userId);
        List<SavingsGoal> upserted = new ArrayList<>();
        for (SavingsGoal goal : findAllByUserId(validUserId)) {
            Instant updated = updatedAtByKey.getOrDefault(validUserId + "|" + goal.id(), Instant.EPOCH);
            if (!updated.isBefore(since) || since.equals(Instant.EPOCH)) {
                upserted.add(goal);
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
    public boolean deleteByIdAndUserId(String goalId, String userId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        if (goalId == null || goalId.trim().isEmpty()) {
            throw new IllegalArgumentException("Goal ID must not be blank.");
        }
        Map<String, SavingsGoal> goals = loadAllById();
        SavingsGoal existing = goals.get(goalId);
        if (existing == null || !existing.userId().equals(validUserId)) {
            return false;
        }
        goals.remove(goalId);
        Instant now = Instant.now();
        String key = validUserId + "|" + goalId;
        deletedAtByKey.put(key, now);
        updatedAtByKey.put(key, now);
        persistAll(new ArrayList<>(goals.values()));
        return true;
    }

    @Override
    public void deleteAllByUserId(String userId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Map<String, SavingsGoal> goals = loadAllById();
        String prefix = validUserId + "|";
        updatedAtByKey.keySet().removeIf(k -> k.startsWith(prefix));
        deletedAtByKey.keySet().removeIf(k -> k.startsWith(prefix));
        if (goals.values().removeIf(g -> g.userId().equals(validUserId))) {
            persistAll(new ArrayList<>(goals.values()));
        }
    }

    private Map<String, SavingsGoal> loadAllById() {
        String content = readFileContent();
        List<List<String>> rows = CsvCodec.parseRecords(content);
        Map<String, SavingsGoal> goals = new LinkedHashMap<>();
        if (rows.isEmpty()) {
            return goals;
        }

        boolean hasUserId;
        if (V3_HEADERS.equals(rows.get(0))) {
            hasUserId = true;
        } else if (LEGACY_HEADERS.equals(rows.get(0))) {
            hasUserId = false;
        } else {
            throw new StorageException("Invalid savings goals CSV header in " + csvFilePath);
        }

        for (int i = 1; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            int offset = hasUserId ? 1 : 0;
            String userId = hasUserId ? row.get(1) : UserAccount.DEFAULT_LOCAL_USER_ID;
            String rawDate = row.get(4 + offset).trim();
            LocalDate targetDate = rawDate.isEmpty() ? null : LocalDate.parse(rawDate);
            SavingsGoal goal = SavingsGoal.reconstitute(
                    row.get(0), userId, row.get(1 + offset),
                    new BigDecimal(row.get(2 + offset).trim()),
                    new BigDecimal(row.get(3 + offset).trim()),
                    targetDate
            );
            goals.put(goal.id(), goal);
        }
        return goals;
    }

    private String readFileContent() {
        try {
            return Files.readString(csvFilePath, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new StorageException("Failed to read savings goals file: " + csvFilePath, e);
        }
    }

    private void persistAll(List<SavingsGoal> goals) {
        StringBuilder builder = new StringBuilder();
        builder.append(HEADER_LINE).append(System.lineSeparator());
        for (SavingsGoal goal : goals) {
            builder.append(CsvCodec.formatRow(List.of(
                    goal.id(),
                    goal.userId(),
                    goal.name(),
                    goal.targetAmount().amount().toPlainString(),
                    goal.savedAmount().amount().toPlainString(),
                    goal.targetDate() == null ? "" : goal.targetDate().toString()
            ))).append(System.lineSeparator());
        }
        CsvCodec.writeAtomically(csvFilePath, builder.toString());
    }
}
