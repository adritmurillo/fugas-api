-- V4: Pending Review Inbox ("Por confirmar") + Per-User Learned Merchant Auto-Categorization Rules.
-- Strictly tenant-isolated by user_id with ON DELETE CASCADE for Right to Erasure.

CREATE TABLE IF NOT EXISTS merchant_rules (
    user_id           VARCHAR(36)  NOT NULL,
    entry_kind        VARCHAR(16)  NOT NULL CHECK (entry_kind IN ('EXPENSE', 'INCOME')),
    merchant_key      VARCHAR(120) NOT NULL,
    display_name      VARCHAR(120) NOT NULL DEFAULT '',
    expense_category  VARCHAR(32),
    expense_nature    VARCHAR(16),
    income_category   VARCHAR(32),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT pk_merchant_rules PRIMARY KEY (user_id, entry_kind, merchant_key),
    CONSTRAINT fk_merchant_rules_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_merchant_rules_user
    ON merchant_rules (user_id, updated_at DESC);

CREATE TABLE IF NOT EXISTS pending_transactions (
    id                    VARCHAR(36)    PRIMARY KEY,
    user_id               VARCHAR(36)    NOT NULL,
    entry_kind            VARCHAR(16)    NOT NULL CHECK (entry_kind IN ('EXPENSE', 'INCOME')),
    tx_date               DATE           NOT NULL,
    original_amount       NUMERIC(14, 2) NOT NULL CHECK (original_amount > 0),
    original_currency     VARCHAR(3)     NOT NULL CHECK (original_currency IN ('PEN', 'USD')),
    exchange_rate_to_pen  NUMERIC(12, 4) NOT NULL CHECK (exchange_rate_to_pen > 0),
    base_amount_pen       NUMERIC(14, 2) NOT NULL CHECK (base_amount_pen > 0),
    expense_category      VARCHAR(32),
    expense_nature        VARCHAR(16),
    income_category       VARCHAR(32),
    description           VARCHAR(120)   NOT NULL DEFAULT '',
    source_channel        VARCHAR(32)    NOT NULL DEFAULT 'APPLE_PAY',
    external_hash         VARCHAR(64),
    status                VARCHAR(16)    NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'CONFIRMED', 'DISMISSED')),
    created_at            TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    resolved_at           TIMESTAMPTZ,
    CONSTRAINT fk_pending_transactions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_pending_user_external_hash
    ON pending_transactions (user_id, external_hash)
    WHERE external_hash IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_pending_user_status_created
    ON pending_transactions (user_id, status, created_at DESC);
