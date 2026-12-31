package com.apextrade.domain;

import java.util.Locale;
import java.util.Objects;

/**
 * Immutable order instruction. {@code clientOrderId} is the idempotency key: resubmitting the same id must never
 * create a second order.
 *
 * @param limitPriceE4 limit price (E4 fixed point); {@code 0} means "no limit" and is only valid for non-LIMIT types
 */
public record OrderRequest(
        String clientOrderId,
        String account,
        String symbol,
        Side side,
        long quantity,
        OrderType type,
        long limitPriceE4,
        TimeInForce tif,
        String venue) {

    public OrderRequest {
        if (clientOrderId == null || clientOrderId.isBlank()) {
            throw new IllegalArgumentException("clientOrderId is required");
        }
        Objects.requireNonNull(account, "account");
        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException("symbol is required");
        }
        Objects.requireNonNull(side, "side");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(tif, "tif");
        Objects.requireNonNull(venue, "venue");
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        if (limitPriceE4 < 0) {
            throw new IllegalArgumentException("limit price must not be negative");
        }
        if (type == OrderType.LIMIT && limitPriceE4 == 0) {
            throw new IllegalArgumentException("LIMIT orders require a limit price");
        }
        symbol = symbol.trim().toUpperCase(Locale.ROOT);
    }

    public boolean isShort() {
        return side.isShort();
    }

    public boolean hasLimit() {
        return limitPriceE4 > 0;
    }
}
