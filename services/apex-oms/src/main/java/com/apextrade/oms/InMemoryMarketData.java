package com.apextrade.oms;

import com.apextrade.domain.MarketDataProvider;
import com.apextrade.domain.MarketSnapshot;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class InMemoryMarketData implements MarketDataProvider {
    private final ConcurrentMap<String, MarketSnapshot> snapshots = new ConcurrentHashMap<>();

    public void update(MarketSnapshot snapshot) {
        snapshots.put(snapshot.symbol(), snapshot);
    }

    @Override
    public Optional<MarketSnapshot> snapshot(String symbol) {
        return Optional.ofNullable(snapshots.get(symbol));
    }
}
