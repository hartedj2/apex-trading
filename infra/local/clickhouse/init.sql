-- Tick store (ADR 0004: ClickHouse hot/warm; Iceberg on S3 for cold).
CREATE DATABASE IF NOT EXISTS marketdata;

CREATE TABLE IF NOT EXISTS marketdata.quotes
(
    ts        DateTime64(9, 'UTC') CODEC(Delta, ZSTD),
    symbol    LowCardinality(String),
    venue     LowCardinality(String),
    bid_e4    Int64 CODEC(Delta, ZSTD),
    ask_e4    Int64 CODEC(Delta, ZSTD),
    bid_size  UInt32,
    ask_size  UInt32
)
ENGINE = MergeTree
PARTITION BY toYYYYMMDD(ts)
ORDER BY (symbol, ts)
TTL toDateTime(ts) + INTERVAL 90 DAY;

CREATE TABLE IF NOT EXISTS marketdata.trades
(
    ts        DateTime64(9, 'UTC') CODEC(Delta, ZSTD),
    symbol    LowCardinality(String),
    venue     LowCardinality(String),
    price_e4  Int64 CODEC(Delta, ZSTD),
    size      UInt32
)
ENGINE = MergeTree
PARTITION BY toYYYYMMDD(ts)
ORDER BY (symbol, ts)
TTL toDateTime(ts) + INTERVAL 90 DAY;
