package com.microexpense.tracker.infrastructure.config;

import com.microexpense.tracker.application.port.out.BudgetRepositoryPort;
import com.microexpense.tracker.application.port.out.ExpenseRepositoryPort;
import com.microexpense.tracker.application.port.out.IncomeRepositoryPort;
import com.microexpense.tracker.application.port.out.MerchantRuleRepositoryPort;
import com.microexpense.tracker.application.port.out.PendingTransactionRepositoryPort;
import com.microexpense.tracker.application.port.out.SavingsGoalRepositoryPort;
import com.microexpense.tracker.application.port.out.UserAccountRepositoryPort;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.adapter.JpaBudgetPersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.adapter.JpaExpensePersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.adapter.JpaIncomePersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.adapter.JpaMerchantRulePersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.adapter.JpaPendingTransactionPersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.adapter.JpaSavingsGoalPersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.adapter.JpaUserAccountPersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository.SpringDataBudgetRepository;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository.SpringDataExpenseRepository;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository.SpringDataIncomeRepository;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository.SpringDataMerchantRuleRepository;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository.SpringDataPendingTransactionRepository;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository.SpringDataSavingsGoalRepository;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository.SpringDataUserAccountRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
@ConditionalOnProperty(name = "tracker.storage.mode", havingValue = "jpa", matchIfMissing = true)
public class JpaPersistenceConfiguration {

    @Bean
    public UserAccountRepositoryPort jpaUserAccountRepositoryPort(SpringDataUserAccountRepository repository) {
        return new JpaUserAccountPersistenceAdapter(repository);
    }

    @Bean
    public ExpenseRepositoryPort jpaExpenseRepositoryPort(SpringDataExpenseRepository repository, Clock clock) {
        return new JpaExpensePersistenceAdapter(repository, clock);
    }

    @Bean
    public IncomeRepositoryPort jpaIncomeRepositoryPort(SpringDataIncomeRepository repository, Clock clock) {
        return new JpaIncomePersistenceAdapter(repository, clock);
    }

    @Bean
    public BudgetRepositoryPort jpaBudgetRepositoryPort(SpringDataBudgetRepository repository, Clock clock) {
        return new JpaBudgetPersistenceAdapter(repository, clock);
    }

    @Bean
    public SavingsGoalRepositoryPort jpaSavingsGoalRepositoryPort(
            SpringDataSavingsGoalRepository repository,
            Clock clock
    ) {
        return new JpaSavingsGoalPersistenceAdapter(repository, clock);
    }

    @Bean
    public PendingTransactionRepositoryPort jpaPendingTransactionRepositoryPort(
            SpringDataPendingTransactionRepository repository
    ) {
        return new JpaPendingTransactionPersistenceAdapter(repository);
    }

    @Bean
    public MerchantRuleRepositoryPort jpaMerchantRuleRepositoryPort(
            SpringDataMerchantRuleRepository repository
    ) {
        return new JpaMerchantRulePersistenceAdapter(repository);
    }
}
