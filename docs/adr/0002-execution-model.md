# ADR 0002: Execution and regulatory model

Status: Accepted

## Decision
Start with a Broker-as-a-Service API (Alpaca or IBKR) as the execution venue, behind the `BrokerGateway` SPI. Keep
the SPI venue-neutral so FIX 4.4 / OUCH direct-exchange gateways can be added without touching the OMS.

## Consequences
- The broker carries exchange membership, clearing and most licensing. Phase 4 scope becomes broker conformance
  testing and drop-copy reconciliation instead of exchange certification.
- ApexTrade still enforces its own 15c3-5 style controls, kill switch and audit trail; broker-side controls are a
  second layer, not a replacement.
- Revisit direct membership when volume or latency requirements justify the cost and the licensing timeline.
