# Roadmap

Based on the 22-week plan. Checked items exist in the repo today.

## Phase 1 (weeks 1–4): Foundations
- [x] Monorepo, Maven multi-module build, CI workflow
- [x] Domain model, risk gate, OMS, simulated gateway, audit log
- [x] UI prototype
- [x] Terraform dual-AZ VPC skeleton
- [ ] EKS, KMS CMKs, Secrets Manager, remote Terraform state
- [ ] PTP/chrony clock sync plan

## Phase 2 (weeks 5–10): Execution core
- [x] HTTP/SSE API service wrapping `OrderManagementSystem`; connect the UI
- [ ] Move the API to gRPC/WebSocket; add authentication
- [ ] Alpaca (or IBKR) `BrokerGateway` implementation behind the existing SPI
- [ ] Market data ingest, Kafka topics, ClickHouse sink
- [ ] Smart order router and TWAP/VWAP slicer
- [ ] Positions/P&L and ledger persistence (Postgres)
- [ ] CAT event emission, WORM audit sink
- [ ] Replace `synchronized` OMS entry points with a single-threaded Aeron/Chronicle pipeline

## Phase 3 (weeks 11–14): Quality gates
- [ ] Deterministic replay tests, p99 latency gates (JMH)
- [ ] SAST/DAST, SBOM generation and signing

## Phase 4 (weeks 15–18): Certification
- [ ] Broker/venue conformance testing, drop-copy reconciliation, shadow-mode backtests

## Phase 5 (weeks 19–22): Go-live
- [ ] SOC 2 / pen test, DR drills (RPO 0, RTO < 60 s), capped notional pilot, cutover
