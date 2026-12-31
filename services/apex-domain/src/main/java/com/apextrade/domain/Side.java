package com.apextrade.domain;

/** Order side. {@code SELL_SHORT} is a short sale subject to Reg SHO locate (Rule 203) and SSR (Rule 201). */
public enum Side {
    BUY,
    SELL,
    SELL_SHORT;

    public boolean isBuy() {
        return this == BUY;
    }

    public boolean isShort() {
        return this == SELL_SHORT;
    }
}
