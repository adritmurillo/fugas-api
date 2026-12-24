package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.adapter;

import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.Money;
import com.microexpense.tracker.domain.model.MonthlyBudget;
import com.microexpense.tracker.domain.model.SavingsGoal;
import com.microexpense.tracker.domain.model.TransactionSource;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.ExpenseJpaEntity;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.MonthlyBudgetId;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.MonthlyBudgetJpaEntity;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.SavingsGoalJpaEntity;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository.SpringDataBudgetRepository;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository.SpringDataExpenseRepository;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository.SpringDataSavingsGoalRepository;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JpaPersistenceAdapterTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-16T18:00:00Z"), ZoneOffset.UTC);

    @Test
    void budgetAdapterMutatesManagedEntityOnUpdatePreservingVersionAndTenantKey() throws Exception {
        Map<MonthlyBudgetId, MonthlyBudgetJpaEntity> store = new HashMap<>();
        SpringDataBudgetRepository fakeRepo = createBudgetRepoProxy(store);
        JpaBudgetPersistenceAdapter adapter = new JpaBudgetPersistenceAdapter(fakeRepo, clock);

        YearMonth dec = YearMonth.of(2026, 12);
        MonthlyBudgetId userAKey = new MonthlyBudgetId("user-a", "2026-12");
        adapter.save(MonthlyBudget.pen("user-a", dec, new BigDecimal("1500.00")));
        adapter.save(MonthlyBudget.pen("user-b", dec, new BigDecimal("900.00")));

        MonthlyBudgetJpaEntity managedInstance = store.get(userAKey);
        setPrivateField(managedInstance, "version", 3L);

        adapter.save(MonthlyBudget.pen("user-a", dec, new BigDecimal("1800.00")));
        assertSame(managedInstance, store.get(userAKey), "Must reuse managed JPA entity (anti-BUG-005)");
        assertEquals(3L, store.get(userAKey).getVersion());
        assertEquals(new BigDecimal("1800.00"), adapter.findByUserIdAndMonth("user-a", dec).orElseThrow().limitAmount());
        assertEquals(new BigDecimal("900.00"), adapter.findByUserIdAndMonth("user-b", dec).orElseThrow().limitAmount());
    }

    @Test
    void savingsGoalAdapterEnforcesTenantIsolationAndPreservesVersion() throws Exception {
        Map<String, SavingsGoalJpaEntity> store = new HashMap<>();
        SpringDataSavingsGoalRepository fakeRepo = createSavingsGoalRepoProxy(store);
        JpaSavingsGoalPersistenceAdapter adapter = new JpaSavingsGoalPersistenceAdapter(fakeRepo, clock);

        SavingsGoal goal = SavingsGoal.create("user-a", "Emergency Fund", new BigDecimal("2000.00"), LocalDate.of(2027, 6, 30));
        adapter.save(goal);
        SavingsGoalJpaEntity managedInstance = store.get(goal.id());
        setPrivateField(managedInstance, "version", 1L);

        SavingsGoal funded = goal.contribute(Money.pen(new BigDecimal("500.00")));
        adapter.save(funded);

        assertSame(managedInstance, store.get(goal.id()));
        assertEquals(1L, store.get(goal.id()).getVersion());
        assertTrue(adapter.findByIdAndUserId(goal.id(), "user-b").isEmpty(), "User B cannot access User A goal");
        assertFalse(adapter.deleteByIdAndUserId(goal.id(), "user-b"), "User B cannot delete User A goal");
        assertTrue(adapter.deleteByIdAndUserId(goal.id(), "user-a"));
    }

    @Test
    void expenseAdapterEnforcesTenantScopedHashLookupAndSingleSaveAll() {
        Map<String, ExpenseJpaEntity> store = new HashMap<>();
        AtomicInteger hashQueryCount = new AtomicInteger(0);
        SpringDataExpenseRepository fakeRepo = createExpenseRepoProxy(store, hashQueryCount);
        JpaExpensePersistenceAdapter adapter = new JpaExpensePersistenceAdapter(fakeRepo, clock);

        Expense usdImported = Expense.createImported(
                "user-a",
                LocalDate.of(2026, 12, 15),
                Money.of(new BigDecimal("12.99"), CurrencyCode.USD),
                new BigDecimal("3.75"),
                ExpenseCategory.BILLS_SERVICES,
                ExpenseNature.FIXED,
                "Netflix",
                TransactionSource.YAPE_IMPORT,
                "a".repeat(64)
        );
        adapter.saveAll(List.of(usdImported));

        assertEquals(Set.of("a".repeat(64)), adapter.findExistingExternalHashes("user-a", Set.of("a".repeat(64))));
        assertTrue(adapter.findExistingExternalHashes("user-b", Set.of("a".repeat(64))).isEmpty(), "Hashes are tenant-scoped");
        assertEquals(2, hashQueryCount.get());
        assertFalse(adapter.deleteByIdAndUserId(usdImported.id(), "user-b"));
        assertTrue(adapter.deleteByIdAndUserId(usdImported.id(), "user-a"));
    }

    private SpringDataBudgetRepository createBudgetRepoProxy(Map<MonthlyBudgetId, MonthlyBudgetJpaEntity> store) {
        return (SpringDataBudgetRepository) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{SpringDataBudgetRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findById" -> Optional.ofNullable(store.get(args[0]));
                    case "save" -> {
                        MonthlyBudgetJpaEntity entity = (MonthlyBudgetJpaEntity) args[0];
                        store.put(entity.getId(), entity);
                        yield entity;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );
    }

    private SpringDataSavingsGoalRepository createSavingsGoalRepoProxy(Map<String, SavingsGoalJpaEntity> store) {
        return (SpringDataSavingsGoalRepository) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{SpringDataSavingsGoalRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findByIdAndUserIdAndDeletedAtIsNull" -> {
                        SavingsGoalJpaEntity found = store.get(args[0]);
                        yield (found != null && !found.isDeleted() && found.getUserId().equals(args[1]))
                                ? Optional.of(found)
                                : Optional.empty();
                    }
                    case "findById" -> Optional.ofNullable(store.get(args[0]));
                    case "findAllByUserIdAndDeletedAtIsNull" -> store.values().stream()
                            .filter(g -> !g.isDeleted() && g.getUserId().equals(args[0]))
                            .toList();
                    case "save" -> {
                        SavingsGoalJpaEntity entity = (SavingsGoalJpaEntity) args[0];
                        store.put(entity.getId(), entity);
                        yield entity;
                    }
                    case "softDeleteByIdAndUserId" -> {
                        SavingsGoalJpaEntity found = store.get(args[0]);
                        if (found != null && !found.isDeleted() && found.getUserId().equals(args[1])) {
                            setPrivateField(found, "deletedAt", args[2]);
                            yield 1;
                        }
                        yield 0;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );
    }

    @SuppressWarnings("unchecked")
    private SpringDataExpenseRepository createExpenseRepoProxy(
            Map<String, ExpenseJpaEntity> store,
            AtomicInteger hashQueryCount
    ) {
        return (SpringDataExpenseRepository) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{SpringDataExpenseRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "saveAll" -> {
                        Iterable<ExpenseJpaEntity> entities = (Iterable<ExpenseJpaEntity>) args[0];
                        for (ExpenseJpaEntity entity : entities) {
                            store.put(entity.getId(), entity);
                        }
                        yield List.copyOf(store.values());
                    }
                    case "findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc" ->
                            store.values().stream().filter(e -> !e.isDeleted() && e.getUserId().equals(args[0])).toList();
                    case "findExistingExternalHashes" -> {
                        hashQueryCount.incrementAndGet();
                        String userId = (String) args[0];
                        Set<String> candidates = (Set<String>) args[1];
                        Set<String> found = new HashSet<>();
                        for (ExpenseJpaEntity entity : store.values()) {
                            if (entity.getUserId().equals(userId)
                                    && entity.getExternalHash() != null
                                    && candidates.contains(entity.getExternalHash())) {
                                found.add(entity.getExternalHash());
                            }
                        }
                        yield found;
                    }
                    case "softDeleteByIdAndUserId" -> {
                        ExpenseJpaEntity found = store.get(args[0]);
                        if (found != null && !found.isDeleted() && found.getUserId().equals(args[1])) {
                            setPrivateField(found, "deletedAt", args[2]);
                            yield 1;
                        }
                        yield 0;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );
    }

    private static void setPrivateField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
