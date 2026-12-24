package com.microexpense.tracker.domain.model;

import com.microexpense.tracker.domain.exception.DomainValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainModelTest {

    @Test
    void moneyEnforcesCurrencySafetyAndConvertsUsdToPenAccurately() {
        Money pen = Money.pen(new BigDecimal("100"));
        Money usd = Money.of(new BigDecimal("12.99"), CurrencyCode.USD);

        assertEquals(new BigDecimal("100.00"), pen.amount());
        assertThrows(DomainValidationException.class, () -> pen.add(usd));
        assertThrows(DomainValidationException.class, () -> pen.subtract(usd));
        assertThrows(DomainValidationException.class, () -> Money.pen(new BigDecimal("10.123")));

        Money converted = usd.convertTo(CurrencyCode.PEN, new BigDecimal("3.75"));
        assertEquals(CurrencyCode.PEN, converted.currency());
        assertEquals(new BigDecimal("48.71"), converted.amount()); // 12.99 * 3.75 = 48.7125 -> HALF_UP = 48.71

        assertThrows(DomainValidationException.class, () -> usd.convertTo(CurrencyCode.PEN, null));
        assertThrows(DomainValidationException.class, () -> usd.convertTo(CurrencyCode.PEN, BigDecimal.ZERO));
        assertThrows(DomainValidationException.class, () -> pen.convertTo(CurrencyCode.PEN, new BigDecimal("3.75")));
    }

    @Test
    void monthlyBudgetValidatesPenCurrencyAndPositiveScale() {
        MonthlyBudget whole = MonthlyBudget.pen(YearMonth.of(2026, 12), new BigDecimal("1500"));
        assertEquals(new BigDecimal("1500.00"), whole.limitAmount());

        YearMonth dec = YearMonth.of(2026, 12);
        assertThrows(DomainValidationException.class, () -> new MonthlyBudget(UserAccount.DEFAULT_LOCAL_USER_ID, dec, Money.of(new BigDecimal("500"), CurrencyCode.USD)));
        assertThrows(DomainValidationException.class, () -> MonthlyBudget.pen(dec, BigDecimal.ZERO));
        assertThrows(DomainValidationException.class, () -> MonthlyBudget.pen(dec, new BigDecimal("-10.00")));
        assertThrows(DomainValidationException.class, () -> MonthlyBudget.pen(dec, new BigDecimal("100.123")));
    }

    @Test
    void expenseSupportsMultiCurrencyNatureAndReconstitutionIntegrity() {
        Expense usdSubscription = Expense.create(
                LocalDate.of(2026, 12, 15),
                Money.of(new BigDecimal("10.00"), CurrencyCode.USD),
                new BigDecimal("3.75"),
                ExpenseCategory.BILLS_SERVICES,
                ExpenseNature.FIXED,
                "Cloud hosting"
        );

        assertEquals(8, usdSubscription.id().length());
        assertEquals(CurrencyCode.USD, usdSubscription.originalAmount().currency());
        assertEquals(new BigDecimal("3.7500"), usdSubscription.exchangeRateToPen());
        assertEquals(new BigDecimal("37.50"), usdSubscription.amount());
        assertTrue(usdSubscription.isFixedExpense());
        assertFalse(usdSubscription.isMicroExpense());
        assertTrue(usdSubscription.isInMonth(YearMonth.of(2026, 12)));

        // Reconstituting with tampered base PEN amount must fail-fast
        assertThrows(DomainValidationException.class, () -> Expense.reconstitute(
                "AB12CD34",
                UserAccount.DEFAULT_LOCAL_USER_ID,
                LocalDate.of(2026, 12, 15),
                Money.of(new BigDecimal("10.00"), CurrencyCode.USD),
                new BigDecimal("3.75"),
                Money.pen(new BigDecimal("99.00")),
                ExpenseCategory.BILLS_SERVICES,
                ExpenseNature.FIXED,
                "Tampered",
                TransactionSource.MANUAL,
                null
        ));
    }

    @Test
    void incomeSupportsVariableCashflowSourcesAndUsdConversion() {
        Income businessSale = Income.createPen(
                LocalDate.of(2026, 12, 15),
                new BigDecimal("420.50"),
                IncomeCategory.BUSINESS_SALES,
                "Daily minimarket sales"
        );
        assertEquals(new BigDecimal("420.50"), businessSale.amount());
        assertEquals(IncomeCategory.BUSINESS_SALES, businessSale.category());

        Income freelanceUsd = Income.create(
                LocalDate.of(2026, 12, 16),
                Money.of(new BigDecimal("200.00"), CurrencyCode.USD),
                new BigDecimal("3.74"),
                IncomeCategory.FREELANCE,
                "Client milestone"
        );
        assertEquals(new BigDecimal("748.00"), freelanceUsd.amount());
        assertTrue(freelanceUsd.isInMonth(YearMonth.of(2026, 12)));
    }

    @Test
    void expenseAndIncomeRejectInvalidInputs() {
        LocalDate today = LocalDate.of(2026, 12, 15);
        assertThrows(DomainValidationException.class,
                () -> Expense.createPen(today, BigDecimal.ZERO, ExpenseCategory.OTHER, ExpenseNature.MICRO, ""));
        assertThrows(DomainValidationException.class,
                () -> Expense.createPen(today, new BigDecimal("10.00"), ExpenseCategory.OTHER, ExpenseNature.MICRO, "x".repeat(121)));
        assertThrows(DomainValidationException.class,
                () -> Income.createPen(today, new BigDecimal("-50.00"), IncomeCategory.SALARY, "Negative"));
    }

    @Test
    void enumLookupsWorkAndFailFastOnUnknownValues() {
        assertEquals(ExpenseNature.FIXED, ExpenseNature.fromChoice(1));
        assertEquals(ExpenseNature.MICRO, ExpenseNature.fromStorageValue("micro"));
        assertEquals(IncomeCategory.BUSINESS_SALES, IncomeCategory.fromChoice(2));
        assertEquals(CurrencyCode.USD, CurrencyCode.fromChoice(2));

        assertThrows(DomainValidationException.class, () -> ExpenseNature.fromChoice(4));
        assertThrows(DomainValidationException.class, () -> IncomeCategory.fromStorageValue("Lottery"));
        assertThrows(DomainValidationException.class, () -> CurrencyCode.fromStorageValue("EUR"));
    }
}
