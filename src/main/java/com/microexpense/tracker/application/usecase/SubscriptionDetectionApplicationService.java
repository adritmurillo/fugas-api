package com.microexpense.tracker.application.usecase;

import com.microexpense.tracker.application.dto.DetectedSubscription;
import com.microexpense.tracker.application.port.in.DetectSubscriptionsUseCase;
import com.microexpense.tracker.application.port.out.ExpenseRepositoryPort;
import com.microexpense.tracker.domain.model.UserAccount;
import com.microexpense.tracker.domain.service.SubscriptionDetector;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public class SubscriptionDetectionApplicationService implements DetectSubscriptionsUseCase {

    private final ExpenseRepositoryPort expenseRepositoryPort;
    private final SubscriptionDetector subscriptionDetector;
    private final Clock clock;

    public SubscriptionDetectionApplicationService(
            ExpenseRepositoryPort expenseRepositoryPort,
            SubscriptionDetector subscriptionDetector,
            Clock clock
    ) {
        this.expenseRepositoryPort = Objects.requireNonNull(expenseRepositoryPort);
        this.subscriptionDetector = Objects.requireNonNull(subscriptionDetector);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public List<DetectedSubscription> detectActiveSubscriptions(String userId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        LocalDate today = LocalDate.now(clock);
        return subscriptionDetector
                .detectActiveMonthlySubscriptions(expenseRepositoryPort.findAllByUserId(validUserId), today)
                .stream()
                .map(candidate -> new DetectedSubscription(
                        candidate.merchantKey(),
                        candidate.displayName(),
                        candidate.estimatedMonthlyAmountPen(),
                        candidate.occurrencesDetected(),
                        candidate.lastChargeDate(),
                        candidate.nextExpectedDate(),
                        candidate.daysUntilNextCharge(),
                        candidate.dueSoon()
                ))
                .toList();
    }
}
