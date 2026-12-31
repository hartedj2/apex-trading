package com.apextrade.oms;

import com.apextrade.domain.Fill;
import com.apextrade.domain.MarketDataProvider;
import com.apextrade.domain.MarketSnapshot;
import com.apextrade.domain.Order;
import com.apextrade.domain.OrderRequest;
import com.apextrade.domain.OrderType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.LongSupplier;

/**
 * Deterministic in-process venue for local development, tests and replay. Marketable orders fill completely at
 * the touch; resting limit orders fill when {@link #onMarketData} crosses them. Algo orders (TWAP/VWAP) are
 * treated as a single slice at the touch.
 */
public final class SimulatedGateway implements BrokerGateway {
    private final MarketDataProvider marketData;
    private final LongSupplier nanoClock;
    private final Map<String, Order> working = new LinkedHashMap<>();
    private ExecutionListener listener;

    public SimulatedGateway(MarketDataProvider marketData, LongSupplier nanoClock) {
        this.marketData = marketData;
        this.nanoClock = nanoClock;
    }

    @Override
    public void setListener(ExecutionListener listener) {
        this.listener = listener;
    }

    @Override
    public void submit(Order order) {
        working.put(order.id(), order);
        tryFill(order);
    }

    @Override
    public void cancel(Order order) {
        if (working.remove(order.id()) != null) {
            listener.onCanceled(order.id());
        }
    }

    /** Call after a market-data update to let resting orders cross. */
    public void onMarketData(MarketSnapshot snapshot) {
        for (Order order : new ArrayList<>(working.values())) {
            if (order.request().symbol().equals(snapshot.symbol())) {
                tryFill(order);
            }
        }
    }

    public int workingCount() {
        return working.size();
    }

    private void tryFill(Order order) {
        Optional<MarketSnapshot> snap = marketData.snapshot(order.request().symbol());
        if (snap.isEmpty() || !snap.get().hasValidQuote()) {
            return;
        }
        OrderRequest r = order.request();
        MarketSnapshot s = snap.get();
        boolean buy = r.side().isBuy();
        long touch = buy ? s.askE4() : s.bidE4();
        boolean marketable = r.type() != OrderType.LIMIT || (buy ? r.limitPriceE4() >= touch : r.limitPriceE4() <= touch);
        if (!marketable) {
            return;
        }
        working.remove(order.id());
        String venue = "SOR".equals(r.venue()) ? "SIM" : r.venue();
        listener.onFill(new Fill(order.id(), order.leavesQty(), touch, venue, nanoClock.getAsLong()));
    }
}
