# ApexTrade

Next-generation institutional trading platform: sub-millisecond execution core with inline SEC 15c3-5 pre-trade risk,
a multi-modal data fabric, and a persona-based web UI.

## Decisions locked in

| # | Decision | Choice | ADR |
|---|----------|--------|-----|
| 1 | Hot-path language | Java 21 (Aeron / Chronicle Queue later) | [0001](docs/adr/0001-hot-path-language.md) |
| 2 | Execution model | Broker-as-a-Service first, pluggable FIX gateway | [0002](docs/adr/0002-execution-model.md) |
| 3 | Runtime cloud | AWS | [0003](docs/adr/0003-runtime-cloud.md) |
| 4 | Tick/analytics store | ClickHouse + Apache Iceberg | [0004](docs/adr/0004-tick-store.md) |

## Layout

```
services/
  apex-domain/   Order, Fill, MarketSnapshot, fixed-point Px helpers
  apex-risk/     Pre-trade risk gate (15c3-5), kill switch, restricted list, Reg SHO locate
  apex-api/      HTTP + Server-Sent Events API over the OMS, with a simulated market
  apex-oms/      OMS, BrokerGateway SPI, SimulatedGateway, hash-chained audit log
ui/              React + TypeScript prototype (EMS, OMS blotter, risk/audit, kill switch)
infra/
  local/         Init scripts for docker-compose (ClickHouse, Postgres)
  terraform/     AWS Phase 1 skeleton (dual-AZ VPC)
docs/            Architecture, roadmap, ADRs
```

## Quick start

Prerequisites: JDK 21, Maven 3.9+, Node 20+, Docker (optional).

```bash
# Backend: build and run all tests
mvn verify

# API on http://127.0.0.1:8080 (keep running)
java -jar services/apex-api/target/apex-api-0.1.0-SNAPSHOT.jar

# UI, in a second terminal (proxies /api to the API; override with API_URL)
cd ui
npm install
npm run dev        # http://localhost:5173
npm test           # vitest
npm run typecheck

# Local data stores (Redpanda, ClickHouse, Postgres, Redis)
docker compose up -d
```

## What works today

- Java: order state machine, idempotent submit, pre-trade checks (kill switch, restricted list, max qty, \$1M notional
  cap, price collar, ADV participation, Reg SHO 201 SSR and 203 locate), kill-switch mass cancel, simulated venue,
  SHA-256 hash-chained audit log. Covered by JUnit tests.
- API: state snapshots streamed over Server-Sent Events, order submit/cancel, kill switch and resume. No authentication;
  loopback only. Orders and the audit log are in memory and are lost on restart.
- UI: connected to the API for quotes, orders, risk limits, audit stream and kill switch. The L2 book depth, VWAP line and
  fund allocations are still computed in the browser for display.

See [docs/ROADMAP.md](docs/ROADMAP.md) for what comes next.
