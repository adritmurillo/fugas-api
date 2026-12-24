-- V3: Offline-first sync metadata (server-anchored updated_at + soft-delete tombstones deleted_at).

ALTER TABLE expenses
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS idx_expenses_user_updated
    ON expenses (user_id, updated_at);

ALTER TABLE incomes
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS idx_incomes_user_updated
    ON incomes (user_id, updated_at);

ALTER TABLE savings_goals
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS idx_savings_goals_user_updated
    ON savings_goals (user_id, updated_at);
