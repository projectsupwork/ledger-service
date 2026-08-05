CREATE TABLE accounts (
    id              UUID PRIMARY KEY,
    owner_name      VARCHAR(255) NOT NULL,
    currency        VARCHAR(3) NOT NULL,
    balance         NUMERIC(19, 4) NOT NULL,
    version         BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_accounts_balance_non_negative CHECK (balance >= 0)
);

CREATE TABLE transfers (
    id                  UUID PRIMARY KEY,
    idempotency_key     VARCHAR(255) NOT NULL UNIQUE,
    source_account_id   UUID NOT NULL REFERENCES accounts (id),
    target_account_id   UUID NOT NULL REFERENCES accounts (id),
    amount              NUMERIC(19, 4) NOT NULL,
    currency            VARCHAR(3) NOT NULL,
    created_at          TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_transfers_source_account ON transfers (source_account_id);
CREATE INDEX idx_transfers_target_account ON transfers (target_account_id);
CREATE INDEX idx_transfers_created_at ON transfers (created_at);

CREATE TABLE ledger_entries (
    id              UUID PRIMARY KEY,
    transfer_id     UUID NOT NULL REFERENCES transfers (id),
    account_id      UUID NOT NULL REFERENCES accounts (id),
    direction       VARCHAR(6) NOT NULL CHECK (direction IN ('DEBIT', 'CREDIT')),
    amount          NUMERIC(19, 4) NOT NULL CHECK (amount > 0),
    currency        VARCHAR(3) NOT NULL,
    occurred_at     TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_ledger_entries_account_id ON ledger_entries (account_id, occurred_at);
