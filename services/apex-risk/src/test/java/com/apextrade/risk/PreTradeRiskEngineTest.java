package com.apextrade.risk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.apextrade.domain.MarketSnapshot;
import com.apextrade.domain.OrderRequest;
import com.apextrade.domain.OrderType;
import com.apextrade.domain.Px;
import com.apextrade.domain.Side;
import com.apextrade.domain.TimeInForce;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PreTradeRiskEngineTest {
    private static final MarketSnapshot AAPL =
            new MarketSnapshot("AAPL", Px.of("228.44"), Px.of("228.46"), Px.of("228.45"), 50_000_000L, false);

    private KillSwitch killSwitch;
    private RestrictedList restricted;
    private InMemoryLocateService locates;
    private PreTradeRiskEngine engine;

    @BeforeEach
    void setUp() {
        killSwitch = new KillSwitch();
        restricted = new RestrictedList();
        locates = new InMemoryLocateService();
        locates.setAvailable("AAPL", 10_000);
        engine = new PreTradeRiskEngine(RiskLimits.defaults(), killSwitch, restricted, locates);
    }

    private static OrderRequest order(Side side, long qty, String limit) {
        return new OrderRequest(
                "c-" + System.nanoTime(),
                "FUND-ALPHA",
                "AAPL",
                side,
                qty,
                OrderType.LIMIT,
                Px.of(limit),
                TimeInForce.DAY,
                "SOR");
    }

    private static List<String> failedRules(RiskDecision d) {
        return d.failures().stream().map(RiskCheckResult::rule).toList();
    }

    @Test
    void approvesOrdinaryOrder() {
        RiskDecision d = engine.check(order(Side.BUY, 500, "228.45"), AAPL);
        assertTrue(d.approved(), d.rejectionReason());
    }

    @Test
    void rejectsOrderAboveOneMillionNotional() {
        // 5,000 x 228.45 = $1,142,250
        RiskDecision d = engine.check(order(Side.BUY, 5_000, "228.45"), AAPL);
        assertFalse(d.approved());
        assertEquals(List.of("NOTIONAL_CAP"), failedRules(d));
    }

    @Test
    void acceptsOrderJustUnderCap() {
        // 4,000 x 228.45 = $913,800
        assertTrue(engine.check(order(Side.BUY, 4_000, "228.45"), AAPL).approved());
    }

    @Test
    void rejectsFatFingerPrice() {
        RiskDecision d = engine.check(order(Side.BUY, 100, "250.00"), AAPL);
        assertEquals(List.of("PRICE_COLLAR"), failedRules(d));
    }

    @Test
    void rejectsRestrictedSymbol() {
        restricted.add("aapl");
        assertEquals(List.of("RESTRICTED_LIST"), failedRules(engine.check(order(Side.BUY, 100, "228.45"), AAPL)));
    }

    @Test
    void rejectsWhenKillSwitchEngaged() {
        killSwitch.engage("test");
        assertEquals(List.of("KILL_SWITCH"), failedRules(engine.check(order(Side.BUY, 100, "228.45"), AAPL)));
        killSwitch.reset();
        assertTrue(engine.check(order(Side.BUY, 100, "228.45"), AAPL).approved());
    }

    @Test
    void rejectsExcessAdvParticipation() {
        MarketSnapshot thin =
                new MarketSnapshot("AAPL", Px.of("228.44"), Px.of("228.46"), Px.of("228.45"), 1_000L, false);
        assertEquals(List.of("ADV_PARTICIPATION"), failedRules(engine.check(order(Side.BUY, 100, "228.45"), thin)));
    }

    @Test
    void rejectsWithoutMarketData() {
        assertEquals(List.of("MARKET_DATA"), failedRules(engine.check(order(Side.BUY, 100, "228.45"), null)));
    }

    @Test
    void shortSaleReservesLocateAtomically() {
        assertTrue(engine.check(order(Side.SELL_SHORT, 4_000, "228.45"), AAPL).approved());
        assertEquals(6_000, locates.available("AAPL"));
    }

    @Test
    void shortSaleWithoutInventoryIsRejected() {
        locates.setAvailable("AAPL", 50);
        RiskDecision d = engine.check(order(Side.SELL_SHORT, 100, "228.45"), AAPL);
        assertEquals(List.of("REG_SHO_203_LOCATE"), failedRules(d));
        assertEquals(50, locates.available("AAPL"));
    }

    @Test
    void locateIsNotConsumedWhenAnotherRuleFails() {
        RiskDecision d = engine.check(order(Side.SELL_SHORT, 5_000, "228.45"), AAPL);
        assertFalse(d.approved());
        assertEquals(10_000, locates.available("AAPL"));
    }

    @Test
    void ssrRequiresShortPricedAboveBid() {
        MarketSnapshot ssr =
                new MarketSnapshot("AAPL", Px.of("228.44"), Px.of("228.46"), Px.of("228.45"), 50_000_000L, true);
        assertEquals(
                List.of("REG_SHO_201_SSR"), failedRules(engine.check(order(Side.SELL_SHORT, 100, "228.44"), ssr)));
        assertTrue(engine.check(order(Side.SELL_SHORT, 100, "228.46"), ssr).approved());
    }
}
