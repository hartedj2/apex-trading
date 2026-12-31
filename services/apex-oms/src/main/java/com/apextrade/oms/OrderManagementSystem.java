package com.apextrade.oms;

import com.apextrade.domain.Fill;
import com.apextrade.domain.MarketDataProvider;
import com.apextrade.domain.MarketSnapshot;
import com.apextrade.domain.Order;
import com.apextrade.domain.OrderRequest;
import com.apextrade.domain.Px;
import com.apextrade.risk.PreTradeRiskEngine;
import com.apextrade.risk.RiskCheckResult;
import com.apextrade.risk.RiskDecision;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Order management core. All state changes go through synchronized entry points, which models the single-writer
 * discipline of the eventual lock-free hot path (Aeron/Chronicle Queue, see ADR 0001).
 */
public final class OrderManagementSystem implements ExecutionListener {
    private final PreTradeRiskEngine risk;
    private final MarketDataProvider marketData;
    private final BrokerGateway gateway;
    private final AuditLog audit;

    private final Map<String, Order> ordersById = new LinkedHashMap<>();
    private final Map<String, Order> ordersByClientId = new HashMap<>();
    private final Map<String, Long> positions = new HashMap<>();
    private long nextOrderNo = 1;

    public OrderManagementSystem(
            PreTradeRiskEngine risk, MarketDataProvider marketData, BrokerGateway gateway, AuditLog audit) {
        this.risk = risk;
        this.marketData = marketData;
        this.gateway = gateway;
        this.audit = audit;
        gateway.setListener(this);
    }

    public synchronized SubmitResult submit(OrderRequest request) {
        Order existing = ordersByClientId.get(request.clientOrderId());
        if (existing != null) {
            return new SubmitResult(existing, null, true);
        }

        Order order = new Order(String.format("ORD-%04d", nextOrderNo++), request);
        ordersById.put(order.id(), order);
        ordersByClientId.put(request.clientOrderId(), order);
        audit.append("ORDER_RECEIVED", order.id(), describe(request));

        Optional<MarketSnapshot> snapshot = marketData.snapshot(request.symbol());
        RiskDecision decision = snapshot.isPresent()
                ? risk.check(request, snapshot.get())
                : RiskDecision.of(List.of(RiskCheckResult.fail("MARKET_DATA", "No market data for " + request.symbol())));

        if (!decision.approved()) {
            order.reject(decision.rejectionReason());
            audit.append("RISK_REJECT", order.id(), decision.rejectionReason());
            return new SubmitResult(order, decision, false);
        }

        audit.append("RISK_PASS", order.id(), decision.results().size() + " checks passed");
        order.markWorking();
        audit.append("ORDER_ROUTED", order.id(), request.venue());
        gateway.submit(order);
        return new SubmitResult(order, decision, false);
    }

    /** Requests a cancel; the cancel is confirmed asynchronously via {@link #onCanceled}. */
    public synchronized boolean cancel(String orderId) {
        Order order = ordersById.get(orderId);
        if (order == null || !order.status().isOpen()) {
            return false;
        }
        audit.append("CANCEL_REQUESTED", orderId, "");
        gateway.cancel(order);
        return true;
    }

    /** Engages the global kill switch and mass-cancels every open order. Returns the number of cancels requested. */
    public synchronized int haltAll(String reason) {
        risk.killSwitch().engage(reason);
        audit.append("KILL_SWITCH_ENGAGED", null, reason);
        int requested = 0;
        for (Order order : new ArrayList<>(ordersById.values())) {
            if (cancel(order.id())) {
                requested++;
            }
        }
        return requested;
    }

    public synchronized void resumeTrading() {
        risk.killSwitch().reset();
        audit.append("KILL_SWITCH_RESET", null, "");
    }

    public synchronized Optional<Order> order(String orderId) {
        return Optional.ofNullable(ordersById.get(orderId));
    }

    public synchronized List<Order> orders() {
        return List.copyOf(ordersById.values());
    }

    public synchronized long position(String symbol) {
        return positions.getOrDefault(symbol, 0L);
    }

    public AuditLog audit() {
        return audit;
    }

    @Override
    public synchronized void onFill(Fill fill) {
        Order order = requireOrder(fill.orderId());
        order.applyFill(fill);
        long signed = order.request().side().isBuy() ? fill.quantity() : -fill.quantity();
        positions.merge(order.request().symbol(), signed, Long::sum);
        audit.append(
                "FILL",
                order.id(),
                fill.quantity() + " @ " + Px.fmt(fill.priceE4()) + " " + fill.venue() + " -> " + order.status());
    }

    @Override
    public synchronized void onCanceled(String orderId) {
        Order order = requireOrder(orderId);
        long unfilled = order.leavesQty();
        order.cancel();
        risk.releaseLocate(order.request(), unfilled);
        audit.append("CANCELED", orderId, "unfilled " + unfilled);
    }

    @Override
    public synchronized void onReject(String orderId, String reason) {
        Order order = requireOrder(orderId);
        long unfilled = order.leavesQty();
        order.reject(reason);
        risk.releaseLocate(order.request(), unfilled);
        audit.append("VENUE_REJECT", orderId, reason);
    }

    private Order requireOrder(String orderId) {
        Order order = ordersById.get(orderId);
        if (order == null) {
            throw new IllegalArgumentException("Unknown order " + orderId);
        }
        return order;
    }

    private static String describe(OrderRequest r) {
        String px = r.hasLimit() ? " @ " + Px.fmt(r.limitPriceE4()) : "";
        return r.side() + " " + r.quantity() + " " + r.symbol() + px + " " + r.type() + " " + r.account();
    }
}
