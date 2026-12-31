package com.apextrade.domain;

/**
 * Point-in-time L1 view of a symbol.
 *
 * @param advShares   average daily volume in shares
 * @param ssrActive   whether the Reg SHO Rule 201 short-sale restriction circuit breaker is in effect
 */
public record MarketSnapshot(String symbol, long bidE4, long askE4, long lastE4, long advShares, boolean ssrActive) {

    public boolean hasValidQuote() {
        return bidE4 > 0 && askE4 > 0 && bidE4 <= askE4;
    }

    public long midE4() {
        return (bidE4 + askE4) / 2;
    }
}
