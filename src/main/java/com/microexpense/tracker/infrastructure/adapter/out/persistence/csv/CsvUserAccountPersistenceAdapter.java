package com.microexpense.tracker.infrastructure.adapter.out.persistence.csv;

import com.microexpense.tracker.application.port.out.UserAccountRepositoryPort;
import com.microexpense.tracker.domain.model.UserAccount;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class CsvUserAccountPersistenceAdapter implements UserAccountRepositoryPort {

    private static final List<String> EXPECTED_HEADERS = List.of(
            "id", "email", "password_hash", "full_name", "created_at"
    );
    private static final String HEADER_LINE = CsvCodec.formatRow(EXPECTED_HEADERS);

    private final Path csvFilePath;

    public CsvUserAccountPersistenceAdapter(Path csvFilePath) {
        this.csvFilePath = Objects.requireNonNull(csvFilePath, "Users CSV path must not be null.");
        CsvCodec.ensureFileInitialized(this.csvFilePath, HEADER_LINE);
    }

    @Override
    public Optional<UserAccount> findByEmail(String normalizedEmail) {
        Objects.requireNonNull(normalizedEmail, "Email must not be null.");
        String lookup = normalizedEmail.trim().toLowerCase(Locale.ROOT);
        for (UserAccount user : loadAllById().values()) {
            if (user.email().equals(lookup)) {
                return Optional.of(user);
            }
        }
        return Optional.empty();
    }

    @Override
    public boolean existsByEmail(String normalizedEmail) {
        return findByEmail(normalizedEmail).isPresent();
    }

    @Override
    public void save(UserAccount user) {
        Objects.requireNonNull(user, "UserAccount must not be null.");
        Map<String, UserAccount> users = loadAllById();
        users.put(user.id(), user);
        persistAll(new ArrayList<>(users.values()));
    }

    @Override
    public boolean deleteById(String userId) {
        Objects.requireNonNull(userId, "User ID must not be null.");
        Map<String, UserAccount> users = loadAllById();
        if (users.remove(userId) == null) {
            return false;
        }
        persistAll(new ArrayList<>(users.values()));
        return true;
    }

    private Map<String, UserAccount> loadAllById() {
        String content = readFileContent();
        List<List<String>> rows = CsvCodec.parseRecords(content);
        Map<String, UserAccount> users = new LinkedHashMap<>();
        if (rows.isEmpty()) {
            return users;
        }
        if (!EXPECTED_HEADERS.equals(rows.get(0))) {
            throw new StorageException("Invalid users CSV header in " + csvFilePath);
        }
        for (int i = 1; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            if (row.size() != EXPECTED_HEADERS.size()) {
                throw new StorageException("Corrupt user record at row " + (i + 1));
            }
            UserAccount user = UserAccount.reconstitute(
                    row.get(0), row.get(1), row.get(2), row.get(3), Instant.parse(row.get(4).trim())
            );
            users.put(user.id(), user);
        }
        return users;
    }

    private String readFileContent() {
        try {
            return Files.readString(csvFilePath, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new StorageException("Failed to read users file: " + csvFilePath, e);
        }
    }

    private void persistAll(List<UserAccount> users) {
        StringBuilder builder = new StringBuilder();
        builder.append(HEADER_LINE).append(System.lineSeparator());
        for (UserAccount user : users) {
            builder.append(CsvCodec.formatRow(List.of(
                    user.id(), user.email(), user.passwordHash(), user.fullName(), user.createdAt().toString()
            ))).append(System.lineSeparator());
        }
        CsvCodec.writeAtomically(csvFilePath, builder.toString());
    }
}
