package com.apextrade.domain;

/**
 * Mutable order state machine. Not thread-safe by design: the OMS is the single writer (single-threaded hot path).
 *
 * <pre>
 * PENDING_RISK -> WORKING -> PARTIALLY_FILLED -> FILLED
 *      |             |              |
 *   REJECTED      CANCELED       CANCELED
 * </pre>
 */
public final class Order {
    private final String id;
    private final OrderRequest request;
    private OrderStatus status = OrderStatus.PENDING_RISK;
    private long filledQty;
    private long filledNotionalE4;
    private String rejectReason;

    public Order(String id, OrderRequest request) {
        this.id = id;
        this.request = request;
    }

    public String id() {
        return id;
    }

    public OrderRequest request() {
        return request;
    }

    public OrderStatus status() {
        return status;
    }

    public long filledQty() {
        return filledQty;
    }

    public long leavesQty() {
        return request.quantity() - filledQty;
    }

    /** Volume-weighted average fill price (E4), or 0 when nothing has filled. */
    public long avgPriceE4() {
        return filledQty == 0 ? 0 : filledNotionalE4 / filledQty;
    }

    public String rejectReason() {
        return rejectReason;
    }

    public void markWorking() {
        require(status == OrderStatus.PENDING_RISK, "markWorking");
        status = OrderStatus.WORKING;
    }

    /** Rejects the order. Valid before any fill: at risk check or on a venue reject. */
    public void reject(String reason) {
        require(status == OrderStatus.PENDING_RISK || (status == OrderStatus.WORKING && filledQty == 0), "reject");
        status = OrderStatus.REJECTED;
        rejectReason = reason;
    }

    public void applyFill(Fill fill) {
        require(status.isOpen(), "applyFill");
        if (fill.quantity() > leavesQty()) {
            throw new IllegalStateException("fill " + fill.quantity() + " exceeds leaves " + leavesQty() + " on " + id);
        }
        filledQty += fill.quantity();
        filledNotionalE4 = Math.addExact(filledNotionalE4, Math.multiplyExact(fill.quantity(), fill.priceE4()));
        status = filledQty == request.quantity() ? OrderStatus.FILLED : OrderStatus.PARTIALLY_FILLED;
    }

    public void cancel() {
        require(status.isOpen(), "cancel");
        status = OrderStatus.CANCELED;
    }

    private void require(boolean condition, String action) {
        if (!condition) {
            throw new IllegalStateException("Cannot " + action + " order " + id + " in status " + status);
        }
    }
}
