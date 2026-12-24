package com.microexpense.tracker.application.usecase;

import com.microexpense.tracker.application.dto.StatementImportResult;
import com.microexpense.tracker.application.dto.StatementImportRow;
import com.microexpense.tracker.application.port.in.ImportStatementUseCase;
import com.microexpense.tracker.application.port.out.ExpenseRepositoryPort;
import com.microexpense.tracker.application.port.out.IncomeRepositoryPort;
import com.microexpense.tracker.application.port.out.StatementParserPort;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.Income;
import com.microexpense.tracker.domain.model.IncomeCategory;
import com.microexpense.tracker.domain.model.Money;
import com.microexpense.tracker.domain.model.TransactionSource;
import com.microexpense.tracker.domain.model.UserAccount;
import com.microexpense.tracker.domain.service.TransactionClassifier;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Tenant-isolated, zero-N+1 idempotent batch statement importer using SHA-256 fingerprinting.
 */
public class StatementImportApplicationService implements ImportStatementUseCase {

    private final StatementParserPort statementParserPort;
    private final ExpenseRepositoryPort expenseRepositoryPort;
    private final IncomeRepositoryPort incomeRepositoryPort;
    private final TransactionClassifier transactionClassifier;

    public StatementImportApplicationService(
            StatementParserPort statementParserPort,
            ExpenseRepositoryPort expenseRepositoryPort,
            IncomeRepositoryPort incomeRepositoryPort,
            TransactionClassifier transactionClassifier
    ) {
        this.statementParserPort = Objects.requireNonNull(statementParserPort);
        this.expenseRepositoryPort = Objects.requireNonNull(expenseRepositoryPort);
        this.incomeRepositoryPort = Objects.requireNonNull(incomeRepositoryPort);
        this.transactionClassifier = Objects.requireNonNull(transactionClassifier);
    }

    @Override
    public StatementImportResult importCsvStatement(String userId, String rawCsvContent, TransactionSource source) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(source, "Transaction source must not be null.");
        if (source == TransactionSource.MANUAL) {
            throw new DomainValidationException("Statement import requires a non-MANUAL transaction source.");
        }
        if (rawCsvContent == null || rawCsvContent.trim().isEmpty()) {
            throw new DomainValidationException("Statement CSV content must not be blank.");
        }

        List<StatementImportRow> rows = statementParserPort.parseCsv(rawCsvContent);
        if (rows.isEmpty()) {
            return new StatementImportResult(0, 0, 0, 0);
        }

        Map<String, Integer> occurrenceCounter = new HashMap<>();
        List<HashedRow> hashedRows = new ArrayList<>(rows.size());
        Set<String> candidateExpenseHashes = new HashSet<>();
        Set<String> candidateIncomeHashes = new HashSet<>();

        for (StatementImportRow row : rows) {
            String hash = computeIdempotencyHash(row, source, occurrenceCounter);
            hashedRows.add(new HashedRow(row, hash));
            if (row.isIncome()) {
                candidateIncomeHashes.add(hash);
            } else {
                candidateExpenseHashes.add(hash);
            }
        }

        Set<String> existingExpenseHashes = candidateExpenseHashes.isEmpty()
                ? Set.of()
                : expenseRepositoryPort.findExistingExternalHashes(validUserId, candidateExpenseHashes);
        Set<String> existingIncomeHashes = candidateIncomeHashes.isEmpty()
                ? Set.of()
                : incomeRepositoryPort.findExistingExternalHashes(validUserId, candidateIncomeHashes);

        List<Expense> expensesToSave = new ArrayList<>();
        List<Income> incomesToSave = new ArrayList<>();
        Set<String> seenInCurrentBatch = new HashSet<>();
        int duplicatesSkipped = 0;

        for (HashedRow item : hashedRows) {
            StatementImportRow row = item.row();
            String hash = item.hash();

            boolean alreadyPersisted = row.isIncome()
                    ? existingIncomeHashes.contains(hash)
                    : existingExpenseHashes.contains(hash);
            if (alreadyPersisted || !seenInCurrentBatch.add(hash)) {
                duplicatesSkipped++;
                continue;
            }

            Money originalMoney = Money.of(row.amount(), row.currency());
            BigDecimal normalizedRate = Money.normalizeExchangeRate(row.currency(), row.exchangeRateToPen());
            Money basePen = originalMoney.convertTo(CurrencyCode.PEN, normalizedRate);

            if (row.isIncome()) {
                IncomeCategory category = transactionClassifier.classifyIncomeCategory(row.description());
                incomesToSave.add(Income.createImported(
                        validUserId,
                        row.date(),
                        originalMoney,
                        normalizedRate,
                        category,
                        row.description(),
                        source,
                        hash
                ));
            } else {
                ExpenseCategory category = transactionClassifier.classifyExpenseCategory(row.description());
                ExpenseNature nature = transactionClassifier.classifyExpenseNature(
                        row.description(), basePen.amount(), category
                );
                expensesToSave.add(Expense.createImported(
                        validUserId,
                        row.date(),
                        originalMoney,
                        normalizedRate,
                        category,
                        nature,
                        row.description(),
                        source,
                        hash
                ));
            }
        }

        if (!expensesToSave.isEmpty()) {
            expenseRepositoryPort.saveAll(expensesToSave);
        }
        if (!incomesToSave.isEmpty()) {
            incomeRepositoryPort.saveAll(incomesToSave);
        }

        return new StatementImportResult(
                rows.size(),
                expensesToSave.size(),
                incomesToSave.size(),
                duplicatesSkipped
        );
    }

    private String computeIdempotencyHash(
            StatementImportRow row,
            TransactionSource source,
            Map<String, Integer> occurrenceCounter
    ) {
        String direction = row.isIncome() ? "IN" : "OUT";
        String normalizedAmount = Money.of(row.amount(), row.currency()).amount().toPlainString();

        String fingerprintPayload;
        if (row.operationId() != null && !row.operationId().trim().isEmpty()) {
            String opId = row.operationId().trim().toUpperCase(Locale.ROOT);
            fingerprintPayload = source.name() + "|OP|" + opId + "|" + direction + "|"
                    + row.date() + "|" + normalizedAmount + "|" + row.currency().name();
        } else {
            String normalizedDesc = TransactionClassifier.normalizeMerchantKey(row.description());
            String baseKey = source.name() + "|ROW|" + direction + "|" + row.date() + "|"
                    + normalizedAmount + "|" + row.currency().name() + "|" + normalizedDesc;
            int occurrence = occurrenceCounter.merge(baseKey, 1, Integer::sum);
            fingerprintPayload = baseKey + "|OCC|" + occurrence;
        }

        return sha256Hex(fingerprintPayload);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm is unavailable in this JVM.", e);
        }
    }

    private record HashedRow(StatementImportRow row, String hash) {
    }
}
