package com.apextrade.risk;

import com.apextrade.domain.MarketSnapshot;
import com.apextrade.domain.OrderRequest;
import com.apextrade.domain.Px;
import java.util.ArrayList;
import java.util.List;

/**
 * Synchronous inline pre-trade risk gate (SEC Rule 15c3-5 / Reg SHO). Every rule is evaluated so the UI can show a
 * full checklist; the only side effect (reserving a short-sale locate) happens last and only if everything else passed.
 */
public final class PreTradeRiskEngine {
    private final RiskLimits limits;
    private final KillSwitch killSwitch;
    private final RestrictedList restricted;
    private final LocateService locates;

    public PreTradeRiskEngine(
            RiskLimits limits, KillSwitch killSwitch, RestrictedList restricted, LocateService locates) {
        this.limits = limits;
        this.killSwitch = killSwitch;
        this.restricted = restricted;
        this.locates = locates;
    }

    public KillSwitch killSwitch() {
        return killSwitch;
    }

    public RiskLimits limits() {
        return limits;
    }

    public RiskDecision check(OrderRequest order, MarketSnapshot market) {
        List<RiskCheckResult> out = new ArrayList<>();

        out.add(
                killSwitch.isEngaged()
                        ? RiskCheckResult.fail("KILL_SWITCH", "Trading halted: " + killSwitch.reason())
                        : RiskCheckResult.pass("KILL_SWITCH", "Not engaged"));

        out.add(
                restricted.contains(order.symbol())
                        ? RiskCheckResult.fail("RESTRICTED_LIST", order.symbol() + " is on the restricted list")
                        : RiskCheckResult.pass("RESTRICTED_LIST", "Not restricted"));

        out.add(
                order.quantity() > limits.maxOrderQty()
                        ? RiskCheckResult.fail(
                                "MAX_QTY", order.quantity() + " exceeds max order qty " + limits.maxOrderQty())
                        : RiskCheckResult.pass("MAX_QTY", order.quantity() + " <= " + limits.maxOrderQty()));

        if (market == null || !market.hasValidQuote()) {
            out.add(RiskCheckResult.fail("MARKET_DATA", "No valid NBBO for " + order.symbol()));
            return RiskDecision.of(out);
        }
        out.add(RiskCheckResult.pass("MARKET_DATA", "Valid NBBO"));

        long refPx = order.hasLimit()
                ? order.limitPriceE4()
                : (order.side().isBuy() ? market.askE4() : market.bidE4());
        long notional = Px.notionalUsd(order.quantity(), refPx);
        out.add(
                notional > limits.maxOrderNotionalUsd()
                        ? RiskCheckResult.fail(
                                "NOTIONAL_CAP",
                                "$" + notional + " exceeds cap $" + limits.maxOrderNotionalUsd())
                        : RiskCheckResult.pass(
                                "NOTIONAL_CAP", "$" + notional + " <= $" + limits.maxOrderNotionalUsd()));

        if (order.hasLimit()) {
            long mid = market.midE4();
            long deviationBps = Math.abs(order.limitPriceE4() - mid) * 10_000L / mid;
            out.add(
                    deviationBps > limits.collarBps()
                            ? RiskCheckResult.fail(
                                    "PRICE_COLLAR",
                                    deviationBps + " bps from mid exceeds " + limits.collarBps() + " bps")
                            : RiskCheckResult.pass("PRICE_COLLAR", deviationBps + " bps from mid"));
        } else {
            out.add(RiskCheckResult.pass("PRICE_COLLAR", "No limit price"));
        }

        if (market.advShares() <= 0) {
            out.add(RiskCheckResult.fail("ADV_PARTICIPATION", "No ADV available"));
        } else {
            long bps = order.quantity() * 10_000L / market.advShares();
            out.add(
                    bps > limits.maxAdvBps()
                            ? RiskCheckResult.fail(
                                    "ADV_PARTICIPATION",
                                    bps + " bps of ADV exceeds " + limits.maxAdvBps() + " bps")
                            : RiskCheckResult.pass("ADV_PARTICIPATION", bps + " bps of ADV"));
        }

        if (order.isShort() && market.ssrActive()) {
            boolean ok = order.hasLimit() && order.limitPriceE4() > market.bidE4();
            out.add(
                    ok
                            ? RiskCheckResult.pass("REG_SHO_201_SSR", "Short priced above national best bid")
                            : RiskCheckResult.fail(
                                    "REG_SHO_201_SSR", "SSR active: short must be limit priced above the bid"));
        }

        boolean allPassed = out.stream().allMatch(RiskCheckResult::passed);
        if (order.isShort()) {
            if (!allPassed) {
                out.add(RiskCheckResult.pass("REG_SHO_203_LOCATE", "Skipped; order already rejected"));
            } else if (locates.tryLocate(order.symbol(), order.quantity())) {
                out.add(RiskCheckResult.pass("REG_SHO_203_LOCATE", "Located " + order.quantity() + " shares"));
            } else {
                out.add(RiskCheckResult.fail("REG_SHO_203_LOCATE", "No locate available for " + order.symbol()));
            }
        }

        return RiskDecision.of(out);
    }

    /** Releases a locate reserved by {@link #check} when a short order dies unfilled (in whole or in part). */
    public void releaseLocate(OrderRequest order, long unfilledQty) {
        if (order.isShort() && unfilledQty > 0) {
            locates.release(order.symbol(), unfilledQty);
        }
    }
}
