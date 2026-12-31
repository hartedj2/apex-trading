package com.apextrade.domain;

public enum OrderStatus {
    PENDING_RISK,
    REJECTED,
    WORKING,
    PARTIALLY_FILLED,
    FILLED,
    CANCELED;

    public boolean isOpen() {
        return this == WORKING || this == PARTIALLY_FILLED;
    }

    public boolean isTerminal() {
        return this == REJECTED || this == FILLED || this == CANCELED;
    }
}
