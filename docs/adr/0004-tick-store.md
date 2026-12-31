# ADR 0004: Real-time tick and analytics store

Status: Accepted

## Decision
ClickHouse for hot and warm tick data (30–90 days), paired with Apache Iceberg tables on S3 for cold and lakehouse
data. Schemas live in `infra/local/clickhouse/init.sql`.

## Consequences
- Market data sink connectors target ClickHouse (Kafka engine or a Flink sink) plus an Iceberg writer.
- The VWAP query layer and the backtest data loader read ClickHouse for recent data and Iceberg (Polars/DuckDB)
  for history.
- Prices are stored as `Int64` E4 fixed point to match the Java domain model.
