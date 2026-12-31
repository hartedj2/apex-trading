package com.apextrade.domain;

import java.util.Optional;

public interface MarketDataProvider {
    Optional<MarketSnapshot> snapshot(String symbol);
}
