package com.microexpense.tracker.application.usecase;

import com.microexpense.tracker.application.dto.IngestMobileNotificationCommand;
import com.microexpense.tracker.application.dto.NotificationIngestResult;
import com.microexpense.tracker.application.dto.NotificationIngestStatus;
import com.microexpense.tracker.application.port.in.IngestMobileNotificationUseCase;
import com.microexpense.tracker.application.port.out.ExpenseRepositoryPort;
import com.microexpense.tracker.application.port.out.IncomeRepositoryPort;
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
import com.microexpense.tracker.domain.service.MobileNotificationParser;
import com.microexpense.tracker.domain.service.TransactionClassifier;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Pure application service converting bank/wallet push notifications into idempotent cashflow entries.
 * Automatically ignores ads/OTP notifications and deduplicates Android double-delivery via SHA-256.
 */
public class MobileNotificationApplicationService implements IngestMobileNotificationUseCase {

    private final MobileNotificationParser notificationParser;
    private final TransactionClassifier transactionClassifier;
    private final ExpenseRepositoryPort expenseRepositoryPort;
    private final IncomeRepositoryPort incomeRepositoryPort;
    private final Clock clock;

    public MobileNotificationApplicationService(
            MobileNotificationParser notificationParser,
            TransactionClassifier transactionClassifier,
            ExpenseRepositoryPort expenseRepositoryPort,
            IncomeRepositoryPort incomeRepositoryPort,
            Clock clock
    ) {
        this.notificationParser = Objects.requireNonNull(notificationParser);
        this.transactionClassifier = Objects.requireNonNull(transactionClassifier);
        this.expenseRepositoryPort = Objects.requireNonNull(expenseRepositoryPort);
        this.incomeRepositoryPort = Objects.requireNonNull(incomeRepositoryPort);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public NotificationIngestResult ingestNotification(String userId, IngestMobileNotificationCommand command) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(command, "IngestMobileNotificationCommand must not be null.");

        Optional<MobileNotificationParser.ParsedNotification> parsedOpt =
                notificationParser.parse(command.title(), command.body());
        if (parsedOpt.isEmpty()) {
            return new NotificationIngestResult(
                    NotificationIngestStatus.IGNORED_NON_TRANSACTIONAL,
                    null, null, null,
                    "Notification is not a confirmed cashflow transaction (promo/OTP/noise ignored)."
            );
        }

        MobileNotificationParser.ParsedNotification parsed = parsedOpt.get();
        Instant receivedAt = (command.receivedAt() != null) ? command.receivedAt() : Instant.now(clock);
        LocalDate txDate = receivedAt.atZone(clock.getZone()).toLocalDate();

        BigDecimal exchangeRate = (parsed.currency() == CurrencyCode.PEN)
                ? BigDecimal.ONE
                : command.defaultUsdExchangeRate();
        if (parsed.currency() == CurrencyCode.USD && exchangeRate == null) {
            throw new DomainValidationException(
                    "USD notification detected ($" + parsed.amount() + ") but no defaultUsdExchangeRate was provided."
            );
        }

        Money originalMoney = Money.of(parsed.amount(), parsed.currency());
        BigDecimal normalizedRate = Money.normalizeExchangeRate(parsed.currency(), exchangeRate);
        Money basePen = originalMoney.convertTo(CurrencyCode.PEN, normalizedRate);

        String hash = computeNotificationHash(command, parsed, receivedAt);

        if (parsed.isIncome()) {
            if (!incomeRepositoryPort.findExistingExternalHashes(validUserId, Set.of(hash)).isEmpty()) {
                return new NotificationIngestResult(
                        NotificationIngestStatus.DUPLICATE_SKIPPED,
                        null, basePen.amount(), parsed.merchantOrCounterparty(),
                        "Duplicate mobile income notification skipped."
                );
            }
            IncomeCategory category = transactionClassifier.classifyIncomeCategory(parsed.merchantOrCounterparty());
            Income created = Income.createImported(
                    validUserId, txDate, originalMoney, normalizedRate, category,
                    parsed.merchantOrCounterparty(), TransactionSource.NOTIFICATION_SYNC, hash
            );
            incomeRepositoryPort.save(created);
            return new NotificationIngestResult(
                    NotificationIngestStatus.IMPORTED_INCOME,
                    created.id(), created.amount(), created.description(),
                    "Income automatically recorded from mobile notification."
            );
        }

        if (!expenseRepositoryPort.findExistingExternalHashes(validUserId, Set.of(hash)).isEmpty()) {
            return new NotificationIngestResult(
                    NotificationIngestStatus.DUPLICATE_SKIPPED,
                    null, basePen.amount(), parsed.merchantOrCounterparty(),
                    "Duplicate mobile expense notification skipped."
            );
        }

        ExpenseCategory category = transactionClassifier.classifyExpenseCategory(parsed.merchantOrCounterparty());
        ExpenseNature nature = transactionClassifier.classifyExpenseNature(
                parsed.merchantOrCounterparty(), basePen.amount(), category
        );
        Expense created = Expense.createImported(
                validUserId, txDate, originalMoney, normalizedRate, category, nature,
                parsed.merchantOrCounterparty(), TransactionSource.NOTIFICATION_SYNC, hash
        );
        expenseRepositoryPort.save(created);
        return new NotificationIngestResult(
                NotificationIngestStatus.IMPORTED_EXPENSE,
                created.id(), created.amount(), created.description(),
                "Expense automatically recorded from mobile notification."
        );
    }

    private String computeNotificationHash(
            IngestMobileNotificationCommand command,
            MobileNotificationParser.ParsedNotification parsed,
            Instant receivedAt
    ) {
        String app = command.appPackage() == null ? "unknown" : command.appPackage().trim().toLowerCase(Locale.ROOT);
        String direction = parsed.isIncome() ? "IN" : "OUT";
        String amount = Money.of(parsed.amount(), parsed.currency()).amount().toPlainString();

        String payload;
        if (command.notificationId() != null && !command.notificationId().trim().isEmpty()) {
            payload = "NOTIF|ID|" + app + "|" + command.notificationId().trim() + "|"
                    + direction + "|" + amount + "|" + parsed.currency();
        } else {
            String minuteBucket = receivedAt.truncatedTo(ChronoUnit.MINUTES).toString();
            String merchantKey = TransactionClassifier.normalizeMerchantKey(parsed.merchantOrCounterparty());
            payload = "NOTIF|MIN|" + app + "|" + minuteBucket + "|" + direction + "|"
                    + amount + "|" + parsed.currency() + "|" + merchantKey;
        }
        return sha256Hex(payload);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable.", e);
        }
    }
}
