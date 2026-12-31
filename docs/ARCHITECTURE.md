# Architecture

## Principles

1. **Deterministic hot path.** Order entry, SOR and the pre-trade risk gate run single-writer and allocation-light.
   Everything else (analytics, AI, reporting) is fed asynchronously off the event backbone.
2. **Risk before routing.** No order reaches a venue without a synchronous 15c3-5 decision; the kill switch is
   evaluated first and mass-cancels open orders.
3. **Everything is an event.** Orders, fills, risk decisions and audit events are immutable, ordered and replayable.
   The same strategy and risk code runs in backtests and production.
4. **Open data.** Tick and lakehouse data is stored as Apache Iceberg so Python, Polars and DuckDB can query it
   directly.

## Components

```
                 +-----------------+
  Web UI (React) | WebSocket / gRPC|
                 +--------+--------+
                          |
                 +--------v--------+      +---------------+
                 |   apex-oms      +----->+ BrokerGateway |--> Alpaca / IBKR (first), FIX 4.4 / OUCH (later)
                 | state machine   |      +---------------+
                 +---+---------+---+
                     |         |
          +----------v--+   +--v-------------+
          |  apex-risk  |   | AuditLog (WORM)|
          | 15c3-5 gate |   +----------------+
          +-------------+
                     |
        events --> Redpanda/Kafka --> Flink --> ClickHouse (hot/warm) + Iceberg on S3 (cold)
```

## Data tiers (ADR 0003, 0004)

| Tier | Latency | Engine | Use |
|------|---------|--------|-----|
| Hot in-memory | <1 ms | Redis / in-process | Books, limits, positions |
| Hot OLTP | <10 ms | Postgres (RDS Multi-AZ) | Orders, double-entry ledger |
| Warm | 10 ms to seconds | ClickHouse, OpenSearch | 30–90 day ticks, vector RAG |
| Cold | minutes to hours | S3 Iceberg, Glacier + Object Lock | 7+ year regulatory archive |

## Conventions

- **Prices** are `long` fixed point scaled by 10^4 (`Px`). No `double` on the hot path.
- **Idempotency**: `clientOrderId` is unique; resubmits return the original order.
- **Single writer**: `OrderManagementSystem` serializes state changes. A lock-free ring buffer replaces the
  `synchronized` entry points when the hot path moves to Aeron/Chronicle Queue.
- **Audit**: every state transition appends to a hash-chained log; production sinks to S3 Object Lock.

## Regulatory mapping

| Rule | Where |
|------|-------|
| SEC 15c3-5 | `PreTradeRiskEngine` (notional cap, collar, qty, ADV), `KillSwitch` |
| Reg SHO 203 (locate) | `LocateService`, atomic reservation, released on cancel |
| Reg SHO 201 (SSR) | `PreTradeRiskEngine` SSR check |
| CAT Rule 613 | Planned: async event emitter off the audit stream (Phase 2) |
| SEC 17a-4(f) / FINRA 4511 | Planned: S3 Object Lock archive (Phase 2) |
