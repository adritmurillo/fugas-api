-- V2: Multi-user accounts and strict tenant (user_id) isolation across all financial tables.
-- Uses ON CONFLICT DO NOTHING for system local-user seed (prevents BUG-006 on fresh databases).

CREATE TABLE IF NOT EXISTS users (
    id             VARCHAR(36)  PRIMARY KEY,
    email          VARCHAR(120) NOT NULL UNIQUE,
    password_hash  VARCHAR(100) NOT NULL,
    full_name      VARCHAR(80)  NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

INSERT INTO users (id, email, password_hash, full_name)
VALUES ('local-user', 'local@microexpense.local', '$2a$10$localplaceholderhashnotforlogin00000000000000000000000', 'Local CLI User')
ON CONFLICT (id) DO NOTHING;

-- 1. Expenses tenant isolation
ALTER TABLE expenses
    ADD COLUMN IF NOT EXISTS user_id VARCHAR(36) NOT NULL DEFAULT 'local-user';

ALTER TABLE expenses
    ADD CONSTRAINT fk_expenses_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;

DROP INDEX IF EXISTS uq_expenses_external_hash;
CREATE UNIQUE INDEX uq_expenses_user_external_hash
    ON expenses (user_id, external_hash)
    WHERE external_hash IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_expenses_user_date
    ON expenses (user_id, expense_date DESC);

-- 2. Incomes tenant isolation
ALTER TABLE incomes
    ADD COLUMN IF NOT EXISTS user_id VARCHAR(36) NOT NULL DEFAULT 'local-user';

ALTER TABLE incomes
    ADD CONSTRAINT fk_incomes_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;

DROP INDEX IF EXISTS uq_incomes_external_hash;
CREATE UNIQUE INDEX uq_incomes_user_external_hash
    ON incomes (user_id, external_hash)
    WHERE external_hash IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_incomes_user_date
    ON incomes (user_id, income_date DESC);

-- 3. Monthly budgets composite PK (user_id, year_month)
ALTER TABLE monthly_budgets
    ADD COLUMN IF NOT EXISTS user_id VARCHAR(36) NOT NULL DEFAULT 'local-user';

ALTER TABLE monthly_budgets
    DROP CONSTRAINT IF EXISTS monthly_budgets_pkey;

ALTER TABLE monthly_budgets
    ADD CONSTRAINT pk_monthly_budgets PRIMARY KEY (user_id, year_month);

ALTER TABLE monthly_budgets
    ADD CONSTRAINT fk_monthly_budgets_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;

-- 4. Savings goals tenant isolation
ALTER TABLE savings_goals
    ADD COLUMN IF NOT EXISTS user_id VARCHAR(36) NOT NULL DEFAULT 'local-user';

ALTER TABLE savings_goals
    ADD CONSTRAINT fk_savings_goals_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;

CREATE INDEX IF NOT EXISTS idx_savings_goals_user
    ON savings_goals (user_id);
