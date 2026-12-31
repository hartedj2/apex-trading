package com.apextrade.oms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.apextrade.domain.MarketSnapshot;
import com.apextrade.domain.Order;
import com.apextrade.domain.OrderRequest;
import com.apextrade.domain.OrderStatus;
import com.apextrade.domain.OrderType;
import com.apextrade.domain.Px;
import com.apextrade.domain.Side;
import com.apextrade.domain.TimeInForce;
import com.apextrade.risk.InMemoryLocateService;
import com.apextrade.risk.KillSwitch;
import com.apextrade.risk.PreTradeRiskEngine;
import com.apextrade.risk.RestrictedList;
import com.apextrade.risk.RiskLimits;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OrderManagementSystemTest {
    private InMemoryMarketData marketData;
    private SimulatedGateway gateway;
    private InMemoryLocateService locates;
    private HashChainedAuditLog audit;
    private OrderManagementSystem oms;
    private int seq;

    private static MarketSnapshot aapl(String bid, String ask) {
        return new MarketSnapshot("AAPL", Px.of(bid), Px.of(ask), Px.of(bid), 50_000_000L, false);
    }

    @BeforeEach
    void setUp() {
        AtomicLong clock = new AtomicLong(1_000);
        marketData = new InMemoryMarketData();
        marketData.update(aapl("228.44", "228.46"));
        gateway = new SimulatedGateway(marketData, clock::incrementAndGet);
        locates = new InMemoryLocateService();
        locates.setAvailable("AAPL", 5_000);
        audit = new HashChainedAuditLog(clock::incrementAndGet);
        PreTradeRiskEngine risk =
                new PreTradeRiskEngine(RiskLimits.defaults(), new KillSwitch(), new RestrictedList(), locates);
        oms = new OrderManagementSystem(risk, marketData, gateway, audit);
    }

    private OrderRequest req(Side side, long qty, String limit) {
        return new OrderRequest(
                "client-" + (++seq),
                "FUND-ALPHA",
                "AAPL",
                side,
                qty,
                OrderType.LIMIT,
                Px.of(limit),
                TimeInForce.DAY,
                "SOR");
    }

    @Test
    void marketableLimitFillsAtTheTouch() {
        SubmitResult r = oms.submit(req(Side.BUY, 500, "228.50"));
        assertEquals(OrderStatus.FILLED, r.order().status());
        assertEquals(Px.of("228.46"), r.order().avgPriceE4());
        assertEquals(500, oms.position("AAPL"));
    }

    @Test
    void passiveOrderRestsThenFillsWhenMarketCrosses() {
        Order o = oms.submit(req(Side.BUY, 300, "228.40")).order();
        assertEquals(OrderStatus.WORKING, o.status());

        MarketSnapshot moved = aapl("228.38", "228.40");
        marketData.update(moved);
        gateway.onMarketData(moved);

        assertEquals(OrderStatus.FILLED, o.status());
        assertEquals(Px.of("228.40"), o.avgPriceE4());
    }

    @Test
    void duplicateClientOrderIdIsIdempotent() {
        OrderRequest r = req(Side.BUY, 100, "228.40");
        SubmitResult first = oms.submit(r);
        SubmitResult second = oms.submit(r);
        assertTrue(second.duplicate());
        assertEquals(first.order().id(), second.order().id());
        assertEquals(1, oms.orders().size());
    }

    @Test
    void riskRejectedOrderNeverReachesTheVenue() {
        SubmitResult r = oms.submit(req(Side.BUY, 5_000, "228.40")); // $1.14M > $1M cap
        assertEquals(OrderStatus.REJECTED, r.order().status());
        assertTrue(r.order().rejectReason().contains("NOTIONAL_CAP"));
        assertEquals(0, gateway.workingCount());
    }

    @Test
    void cancelRemovesWorkingOrder() {
        Order o = oms.submit(req(Side.BUY, 300, "228.40")).order();
        assertTrue(oms.cancel(o.id()));
        assertEquals(OrderStatus.CANCELED, o.status());
        assertFalse(oms.cancel(o.id()));
    }

    @Test
    void cancellingShortReleasesLocate() {
        Order o = oms.submit(req(Side.SELL_SHORT, 1_000, "228.60")).order();
        assertEquals(OrderStatus.WORKING, o.status());
        assertEquals(4_000, locates.available("AAPL"));
        oms.cancel(o.id());
        assertEquals(5_000, locates.available("AAPL"));
    }

    @Test
    void killSwitchCancelsWorkingOrdersAndBlocksNewOnes() {
        Order a = oms.submit(req(Side.BUY, 100, "228.30")).order();
        Order b = oms.submit(req(Side.BUY, 100, "228.31")).order();

        assertEquals(2, oms.haltAll("operator"));
        assertEquals(OrderStatus.CANCELED, a.status());
        assertEquals(OrderStatus.CANCELED, b.status());

        SubmitResult blocked = oms.submit(req(Side.BUY, 100, "228.45"));
        assertEquals(OrderStatus.REJECTED, blocked.order().status());
        assertTrue(blocked.order().rejectReason().contains("KILL_SWITCH"));

        oms.resumeTrading();
        assertEquals(OrderStatus.FILLED, oms.submit(req(Side.BUY, 100, "228.50")).order().status());
    }

    @Test
    void auditChainIsContiguousAndVerifies() {
        oms.submit(req(Side.BUY, 100, "228.50"));
        oms.submit(req(Side.BUY, 5_000, "228.50"));
        assertTrue(audit.verify());
        long expected = 1;
        for (AuditEvent e : audit.events()) {
            assertEquals(expected++, e.seq());
        }
    }
}
