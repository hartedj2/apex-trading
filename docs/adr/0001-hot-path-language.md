# ADR 0001: Hot-path implementation language

Status: Accepted

## Decision
Java 21 for the OMS/EMS/SOR and pre-trade risk core, using Aeron (IPC/cluster) and Chronicle Queue (journaling) when
the pipeline moves off the current in-process design.

## Consequences
- Maven toolchain and a JVM CI build (`mvn verify`).
- GC is the main latency risk. Mitigations: fixed-point `long` prices (no `BigDecimal` on the hot path),
  object pooling and off-heap buffers via Agrona, a low-pause collector (ZGC or Shenandoah), CPU pinning, and p99/p99.9
  JMH and replay latency gates in CI (Phase 3).
- No Rust/C++ build tooling in this repository for now. A native component can be added later behind a defined
  interface if profiling demands it.
