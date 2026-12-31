package com.apextrade.risk;

/**
 * Firm-level pre-trade limits (SEC Rule 15c3-5).
 *
 * @param maxOrderNotionalUsd hard cap on single-order notional
 * @param maxOrderQty         fat-finger quantity cap
 * @param collarBps           max distance of a limit price from the mid, in basis points
 * @param maxAdvBps           max order size as a share of average daily volume, in basis points
 */
public record RiskLimits(long maxOrderNotionalUsd, long maxOrderQty, long collarBps, long maxAdvBps) {

    /** Defaults matching the UI prototype: $1M notional cap, 5% price collar, 5% of ADV. */
    public static RiskLimits defaults() {
        return new RiskLimits(1_000_000L, 100_000L, 500L, 500L);
    }
}
