package com.apextrade.risk;

/** Reg SHO Rule 203 short-sale locate. Implementations must decrement inventory atomically. */
public interface LocateService {

    /** Atomically reserves {@code qty} shares to borrow; returns false (and reserves nothing) if unavailable. */
    boolean tryLocate(String symbol, long qty);

    /** Returns previously reserved shares, e.g. when a short order is cancelled or rejected. */
    void release(String symbol, long qty);
}
