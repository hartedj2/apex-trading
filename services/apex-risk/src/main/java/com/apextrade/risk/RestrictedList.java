package com.apextrade.risk;

import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Restricted-list lock (e.g. insider or compliance blocks). */
public final class RestrictedList {
    private final Set<String> symbols = ConcurrentHashMap.newKeySet();

    public void add(String symbol) {
        symbols.add(symbol.toUpperCase(Locale.ROOT));
    }

    public void remove(String symbol) {
        symbols.remove(symbol.toUpperCase(Locale.ROOT));
    }

    public boolean contains(String symbol) {
        return symbols.contains(symbol.toUpperCase(Locale.ROOT));
    }

    public Set<String> snapshot() {
        return Collections.unmodifiableSet(Set.copyOf(symbols));
    }
}
