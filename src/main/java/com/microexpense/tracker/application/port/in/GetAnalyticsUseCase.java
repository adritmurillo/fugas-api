package com.microexpense.tracker.application.port.in;

import com.microexpense.tracker.application.dto.CategoryBreakdown;
import com.microexpense.tracker.application.dto.MonthlySummary;
import com.microexpense.tracker.domain.model.UserAccount;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

public interface GetAnalyticsUseCase {

    LocalDate getToday();

    YearMonth getCurrentMonth();

    MonthlySummary getCurrentMonthSummary(String userId);

    MonthlySummary getMonthlySummary(String userId, YearMonth targetMonth);

    List<CategoryBreakdown> getCurrentMonthCategoryBreakdown(String userId);

    List<CategoryBreakdown> getCategoryBreakdown(String userId, YearMonth targetMonth);

    default MonthlySummary getCurrentMonthSummary() {
        return getCurrentMonthSummary(UserAccount.DEFAULT_LOCAL_USER_ID);
    }

    default MonthlySummary getMonthlySummary(YearMonth targetMonth) {
        return getMonthlySummary(UserAccount.DEFAULT_LOCAL_USER_ID, targetMonth);
    }

    default List<CategoryBreakdown> getCurrentMonthCategoryBreakdown() {
        return getCurrentMonthCategoryBreakdown(UserAccount.DEFAULT_LOCAL_USER_ID);
    }

    default List<CategoryBreakdown> getCategoryBreakdown(YearMonth targetMonth) {
        return getCategoryBreakdown(UserAccount.DEFAULT_LOCAL_USER_ID, targetMonth);
    }
}
