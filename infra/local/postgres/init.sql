-- OMS state and event-sourced double-entry ledger (ADR 0003/0004). Prices are E4 fixed point.
CREATE SCHEMA IF NOT EXISTS oms;
CREATE SCHEMA IF NOT EXISTS ledger;

CREATE TABLE oms.orders (
    order_id         TEXT PRIMARY KEY,
    client_order_id  TEXT NOT NULL UNIQUE,            -- idempotency key
    account          TEXT NOT NULL,
    symbol           TEXT NOT NULL,
    side             TEXT NOT NULL CHECK (side IN ('BUY', 'SELL', 'SELL_SHORT')),
    quantity         BIGINT NOT NULL CHECK (quantity > 0),
    order_type       TEXT NOT NULL,
    limit_price_e4   BIGINT NOT NULL DEFAULT 0,
    status           TEXT NOT NULL,
    filled_qty       BIGINT NOT NULL DEFAULT 0,
    reject_reason    TEXT,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE oms.fills (
    fill_id     BIGSERIAL PRIMARY KEY,
    order_id    TEXT NOT NULL REFERENCES oms.orders (order_id),
    quantity    BIGINT NOT NULL CHECK (quantity > 0),
    price_e4    BIGINT NOT NULL CHECK (price_e4 > 0),
    venue       TEXT NOT NULL,
    filled_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Append-only audit trail; each row commits to the previous row's hash.
CREATE TABLE oms.audit_events (
    seq        BIGSERIAL PRIMARY KEY,
    ts         TIMESTAMPTZ NOT NULL DEFAULT now(),
    type       TEXT NOT NULL,
    order_id   TEXT,
    detail     TEXT NOT NULL,
    prev_hash  CHAR(64) NOT NULL,
    hash       CHAR(64) NOT NULL
);

-- Double-entry ledger: every transaction's entries must sum to zero (enforced by constraint trigger later).
CREATE TABLE ledger.accounts (
    account_id  TEXT PRIMARY KEY,
    kind        TEXT NOT NULL CHECK (kind IN ('ASSET', 'LIABILITY', 'EQUITY', 'INCOME', 'EXPENSE'))
);

CREATE TABLE ledger.entries (
    entry_id    BIGSERIAL PRIMARY KEY,
    txn_id      UUID NOT NULL,
    account_id  TEXT NOT NULL REFERENCES ledger.accounts (account_id),
    amount_e4   BIGINT NOT NULL,                       -- signed; sum per txn_id = 0
    currency    CHAR(3) NOT NULL DEFAULT 'USD',
    posted_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ON ledger.entries (txn_id);
