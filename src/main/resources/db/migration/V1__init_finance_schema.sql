-- V1: Initial PostgreSQL schema for Micro-Expense & Personal Finance Tracker
-- Idempotent and clean on fresh databases (prevents BUG-006).

CREATE TABLE IF NOT EXISTS expenses (
    id                    VARCHAR(36)    PRIMARY KEY,
    expense_date          DATE           NOT NULL,
    original_amount       NUMERIC(14, 2) NOT NULL CHECK (original_amount > 0),
    original_currency     VARCHAR(3)     NOT NULL CHECK (original_currency IN ('PEN', 'USD')),
    exchange_rate_to_pen  NUMERIC(12, 4) NOT NULL CHECK (exchange_rate_to_pen > 0),
    base_amount_pen       NUMERIC(14, 2) NOT NULL CHECK (base_amount_pen > 0),
    category              VARCHAR(32)    NOT NULL,
    nature                VARCHAR(16)    NOT NULL CHECK (nature IN ('FIXED', 'REGULAR', 'MICRO')),
    description           VARCHAR(120)   NOT NULL DEFAULT '',
    source                VARCHAR(32)    NOT NULL DEFAULT 'MANUAL',
    external_hash         VARCHAR(64),
    created_at            TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_expenses_date
    ON expenses (expense_date DESC);

CREATE UNIQUE INDEX IF NOT EXISTS uq_expenses_external_hash
    ON expenses (external_hash)
    WHERE external_hash IS NOT NULL;

CREATE TABLE IF NOT EXISTS incomes (
    id                    VARCHAR(36)    PRIMARY KEY,
    income_date           DATE           NOT NULL,
    original_amount       NUMERIC(14, 2) NOT NULL CHECK (original_amount > 0),
    original_currency     VARCHAR(3)     NOT NULL CHECK (original_currency IN ('PEN', 'USD')),
    exchange_rate_to_pen  NUMERIC(12, 4) NOT NULL CHECK (exchange_rate_to_pen > 0),
    base_amount_pen       NUMERIC(14, 2) NOT NULL CHECK (base_amount_pen > 0),
    category              VARCHAR(32)    NOT NULL,
    description           VARCHAR(120)   NOT NULL DEFAULT '',
    source                VARCHAR(32)    NOT NULL DEFAULT 'MANUAL',
    external_hash         VARCHAR(64),
    created_at            TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_incomes_date
    ON incomes (income_date DESC);

CREATE UNIQUE INDEX IF NOT EXISTS uq_incomes_external_hash
    ON incomes (external_hash)
    WHERE external_hash IS NOT NULL;

CREATE TABLE IF NOT EXISTS monthly_budgets (
    year_month        VARCHAR(7)     PRIMARY KEY,
    limit_amount_pen  NUMERIC(14, 2) NOT NULL CHECK (limit_amount_pen > 0),
    version           BIGINT         NOT NULL DEFAULT 0,
    updated_at        TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS savings_goals (
    id                 VARCHAR(36)    PRIMARY KEY,
    name               VARCHAR(60)    NOT NULL,
    target_amount_pen  NUMERIC(14, 2) NOT NULL CHECK (target_amount_pen > 0),
    saved_amount_pen   NUMERIC(14, 2) NOT NULL CHECK (saved_amount_pen >= 0),
    target_date        DATE,
    version            BIGINT         NOT NULL DEFAULT 0,
    updated_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);
