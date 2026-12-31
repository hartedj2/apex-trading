package com.apextrade.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Fixed-point price helpers. Prices are carried as {@code long} values scaled by 10^4 ("E4") so the hot path
 * never touches floating point or allocates {@link BigDecimal}.
 */
public final class Px {
    public static final long SCALE = 10_000L;

    private Px() {}

    /** Parses a decimal string such as {@code "228.45"} into E4 fixed point. */
    public static long of(String decimal) {
        return new BigDecimal(decimal).setScale(4, RoundingMode.HALF_UP).movePointRight(4).longValueExact();
    }

    /** Formats an E4 price as a plain decimal string. */
    public static String fmt(long pxE4) {
        return BigDecimal.valueOf(pxE4, 4).toPlainString();
    }

    /** Notional in whole USD (truncated) for {@code qty} units at {@code pxE4}. */
    public static long notionalUsd(long qty, long pxE4) {
        return Math.multiplyExact(qty, pxE4) / SCALE;
    }
}
