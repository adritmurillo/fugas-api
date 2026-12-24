package com.microexpense.tracker.domain.model;

import com.microexpense.tracker.domain.exception.DomainValidationException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Immutable Value Object coupling a monetary BigDecimal amount with its {@link CurrencyCode}.
 * Prevents silently adding or comparing incompatible currencies (e.g., PEN + USD).
 */
public record Money(BigDecimal amount, CurrencyCode currency) {

    public static final int MONETARY_SCALE = 2;
    public static final int EXCHANGE_RATE_SCALE = 4;

    public Money {
        Objects.requireNonNull(amount, "Money amount must not be null.");
        Objects.requireNonNull(currency, "Currency code must not be null.");

        if (amount.stripTrailingZeros().scale() > MONETARY_SCALE) {
            throw new DomainValidationException(
                    "Monetary amount cannot have more than " + MONETARY_SCALE + " decimal places."
            );
        }
        amount = amount.setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
    }

    public static Money of(BigDecimal amount, CurrencyCode currency) {
        return new Money(amount, currency);
    }

    public static Money pen(BigDecimal amount) {
        return new Money(amount, CurrencyCode.PEN);
    }

    public static Money zero(CurrencyCode currency) {
        return new Money(BigDecimal.ZERO, currency);
    }

    public boolean isPositive() {
        return amount.compareTo(BigDecimal.ZERO) > 0;
    }

    public boolean isZero() {
        return amount.compareTo(BigDecimal.ZERO) == 0;
    }

    public boolean isNegative() {
        return amount.compareTo(BigDecimal.ZERO) < 0;
    }

    public Money add(Money other) {
        requireSameCurrency(other);
        return new Money(this.amount.add(other.amount), this.currency);
    }

    public Money subtract(Money other) {
        requireSameCurrency(other);
        return new Money(this.amount.subtract(other.amount), this.currency);
    }

    public int compareAmountTo(Money other) {
        requireSameCurrency(other);
        return this.amount.compareTo(other.amount);
    }

    /**
     * Converts this amount to {@code targetCurrency} using the given positive exchange rate.
     * When currencies already match, the exchange rate must be 1 (or null).
     */
    public Money convertTo(CurrencyCode targetCurrency, BigDecimal exchangeRate) {
        Objects.requireNonNull(targetCurrency, "Target currency must not be null.");

        if (this.currency == targetCurrency) {
            if (exchangeRate != null && exchangeRate.compareTo(BigDecimal.ONE) != 0) {
                throw new DomainValidationException(
                        "Exchange rate must be 1.0000 when converting within the same currency (" + targetCurrency + ")."
                );
            }
            return this;
        }

        BigDecimal validatedRate = validateExchangeRate(exchangeRate);
        BigDecimal converted = this.amount
                .multiply(validatedRate)
                .setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
        return new Money(converted, targetCurrency);
    }

    public static BigDecimal normalizeExchangeRate(CurrencyCode sourceCurrency, BigDecimal rawExchangeRate) {
        Objects.requireNonNull(sourceCurrency, "Source currency must not be null.");
        if (sourceCurrency == CurrencyCode.PEN) {
            if (rawExchangeRate != null && rawExchangeRate.compareTo(BigDecimal.ONE) != 0) {
                throw new DomainValidationException(
                        "Exchange rate to PEN must be 1.0000 when the transaction currency is already PEN."
                );
            }
            return BigDecimal.ONE.setScale(EXCHANGE_RATE_SCALE, RoundingMode.HALF_UP);
        }
        return validateExchangeRate(rawExchangeRate);
    }

    private static BigDecimal validateExchangeRate(BigDecimal rate) {
        if (rate == null) {
            throw new DomainValidationException("Exchange rate to PEN is required for foreign currency transactions.");
        }
        if (rate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainValidationException("Exchange rate must be greater than zero.");
        }
        if (rate.stripTrailingZeros().scale() > EXCHANGE_RATE_SCALE) {
            throw new DomainValidationException(
                    "Exchange rate cannot have more than " + EXCHANGE_RATE_SCALE + " decimal places."
            );
        }
        return rate.setScale(EXCHANGE_RATE_SCALE, RoundingMode.HALF_UP);
    }

    private void requireSameCurrency(Money other) {
        Objects.requireNonNull(other, "Other Money value must not be null.");
        if (this.currency != other.currency) {
            throw new DomainValidationException(
                    "Currency mismatch: cannot combine " + this.currency + " with " + other.currency + "."
            );
        }
    }
}
