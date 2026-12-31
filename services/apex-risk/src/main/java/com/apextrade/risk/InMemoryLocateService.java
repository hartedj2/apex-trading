package com.apextrade.risk;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;

/** In-memory easy-to-borrow inventory with CAS-based atomic decrement. Replace with a prime-broker feed later. */
public final class InMemoryLocateService implements LocateService {
    private final ConcurrentMap<String, AtomicLong> inventory = new ConcurrentHashMap<>();

    public void setAvailable(String symbol, long shares) {
        inventory.computeIfAbsent(key(symbol), k -> new AtomicLong()).set(shares);
    }

    public long available(String symbol) {
        AtomicLong a = inventory.get(key(symbol));
        return a == null ? 0 : a.get();
    }

    @Override
    public boolean tryLocate(String symbol, long qty) {
        AtomicLong a = inventory.get(key(symbol));
        if (a == null) {
            return false;
        }
        while (true) {
            long current = a.get();
            if (current < qty) {
                return false;
            }
            if (a.compareAndSet(current, current - qty)) {
                return true;
            }
        }
    }

    @Override
    public void release(String symbol, long qty) {
        inventory.computeIfAbsent(key(symbol), k -> new AtomicLong()).addAndGet(qty);
    }

    private static String key(String symbol) {
        return symbol.toUpperCase(Locale.ROOT);
    }
}
