package com.apextrade.api;

import com.apextrade.api.Dtos.AuditDto;
import com.apextrade.api.Dtos.CheckDto;
import com.apextrade.api.Dtos.LimitsDto;
import com.apextrade.api.Dtos.OrderDto;
import com.apextrade.api.Dtos.QuoteDto;
import com.apextrade.api.Dtos.StateDto;
import com.apextrade.api.Dtos.SubmitRequest;
import com.apextrade.api.Dtos.SubmitResponse;
import com.apextrade.domain.MarketSnapshot;
import com.apextrade.domain.Order;
import com.apextrade.domain.OrderRequest;
import com.apextrade.domain.OrderType;
import com.apextrade.domain.Px;
import com.apextrade.domain.Side;
import com.apextrade.domain.TimeInForce;
import com.apextrade.oms.AuditEvent;
import com.apextrade.oms.HashChainedAuditLog;
import com.apextrade.oms.InMemoryMarketData;
import com.apextrade.oms.OrderManagementSystem;
import com.apextrade.oms.SimulatedGateway;
import com.apextrade.oms.SubmitResult;
import com.apextrade.risk.InMemoryLocateService;
import com.apextrade.risk.KillSwitch;
import com.apextrade.risk.PreTradeRiskEngine;
import com.apextrade.risk.RestrictedList;
import com.apextrade.risk.RiskLimits;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Wires the real OMS, risk engine, simulated venue and market simulator together. Every public method is
 * synchronized, so HTTP threads and the market ticker see a single consistent writer.
 */
public final class ApexEngine {
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.of("America/New_York"));
    private static final int AUDIT_WINDOW = 200;

    private final MarketSimulator sim;
    private final InMemoryMarketData marketData = new InMemoryMarketData();
    private final SimulatedGateway gateway;
    private final HashChainedAuditLog audit;
    private final PreTradeRiskEngine risk;
    private final OrderManagementSystem oms;
    private final Map<String, String> orderTimes = new HashMap<>();
    private final LongSupplier epochNanos;

    public ApexEngine(long seed, LongSupplier epochNanos) {
        this.epochNanos = epochNanos;
        this.sim = new MarketSimulator(seed);
        sim.initial().forEach(marketData::update);

        InMemoryLocateService locates = new InMemoryLocateService();
        MarketSimulator.SPECS.forEach(s -> locates.setAvailable(s.sym(), 1_000_000));

        this.gateway = new SimulatedGateway(marketData, epochNanos);
        this.audit = new HashChainedAuditLog(epochNanos);
        this.risk = new PreTradeRiskEngine(RiskLimits.defaults(), new KillSwitch(), new RestrictedList(), locates);
        this.oms = new OrderManagementSystem(risk, marketData, gateway, audit);
        audit.append("SESSION_OPENED", null, "Risk limits loaded; simulated gateway ready");
    }

    public static ApexEngine create(long seed) {
        return new ApexEngine(seed, () -> {
            Instant now = Instant.now();
            return now.getEpochSecond() * 1_000_000_000L + now.getNano();
        });
    }

    public synchronized SubmitResponse submit(SubmitRequest req) {
        Side side = parseEnum(Side.class, "side", req.side());
        OrderType type = parseEnum(OrderType.class, "type", req.type());
        TimeInForce tif = req.tif() == null ? TimeInForce.DAY : parseEnum(TimeInForce.class, "tif", req.tif());
        long limit = req.limitPrice() == null ? 0 : Px.of(req.limitPrice().toPlainString());
        String clientId = req.clientOrderId() == null || req.clientOrderId().isBlank()
                ? UUID.randomUUID().toString()
                : req.clientOrderId();

        OrderRequest request = new OrderRequest(
                clientId,
                req.account() == null ? "DEFAULT" : req.account(),
                req.symbol(),
                side,
                req.quantity(),
                type,
                limit,
                tif,
                req.venue() == null ? "SOR" : req.venue());

        SubmitResult result = oms.submit(request);
        Order order = result.order();
        if (!result.duplicate()) {
            orderTimes.put(order.id(), formatTime(epochNanos.getAsLong()));
        }
        List<CheckDto> checks = result.decision() == null
                ? List.of()
                : result.decision().results().stream()
                        .map(c -> new CheckDto(c.rule(), c.passed(), c.detail()))
                        .toList();
        return new SubmitResponse(order.id(), order.status().name(), result.duplicate(), order.rejectReason(), checks);
    }

    public synchronized boolean hasOrder(String orderId) {
        return oms.order(orderId).isPresent();
    }

    /** @return true if a cancel was requested; false if the order is unknown or no longer open */
    public synchronized boolean cancel(String orderId) {
        return oms.cancel(orderId);
    }

    public synchronized int kill(String reason) {
        return oms.haltAll(reason == null || reason.isBlank() ? "operator" : reason);
    }

    public synchronized void resume() {
        oms.resumeTrading();
    }

    public synchronized void tick() {
        for (MarketSnapshot s : sim.step()) {
            marketData.update(s);
            gateway.onMarketData(s);
        }
    }

    public synchronized StateDto snapshot() {
        List<QuoteDto> quotes = new ArrayList<>();
        for (MarketSimulator.Spec spec : MarketSimulator.SPECS) {
            MarketSnapshot s = marketData.snapshot(spec.sym()).orElseThrow();
            quotes.add(new QuoteDto(
                    spec.sym(),
                    spec.name(),
                    px(s.bidE4()),
                    px(s.askE4()),
                    px(spec.openE4()),
                    spec.adv(),
                    px(spec.tickE4()),
                    spec.decimals()));
        }

        List<OrderDto> orders = new ArrayList<>(oms.orders().stream().map(this::toDto).toList());
        Collections.reverse(orders);

        List<AuditEvent> events = audit.events();
        List<AuditDto> auditDtos = new ArrayList<>();
        for (int i = events.size() - 1; i >= 0 && auditDtos.size() < AUDIT_WINDOW; i--) {
            AuditEvent e = events.get(i);
            auditDtos.add(new AuditDto(
                    e.seq(), formatTime(e.timestampNanos()), e.type(), e.orderId(), e.detail(), e.hash()));
        }

        var limits = risk.limits();
        return new StateDto(
                quotes,
                orders,
                auditDtos,
                risk.killSwitch().isEngaged(),
                risk.killSwitch().reason(),
                audit.verify(),
                events.size(),
                new LimitsDto(limits.maxOrderNotionalUsd(), limits.maxOrderQty(), limits.collarBps(), limits.maxAdvBps()));
    }

    private OrderDto toDto(Order o) {
        var r = o.request();
        return new OrderDto(
                o.id(),
                orderTimes.getOrDefault(o.id(), ""),
                r.side().name(),
                r.symbol(),
                r.quantity(),
                o.filledQty(),
                px(r.limitPriceE4()),
                px(o.avgPriceE4()),
                r.type().name(),
                r.venue(),
                r.account(),
                o.status().name(),
                o.rejectReason());
    }

    private static double px(long e4) {
        return e4 / (double) Px.SCALE;
    }

    private static String formatTime(long epochNanos) {
        return TIME.format(Instant.ofEpochSecond(0, epochNanos));
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String field, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("invalid " + field + ": " + value);
        }
    }
}
