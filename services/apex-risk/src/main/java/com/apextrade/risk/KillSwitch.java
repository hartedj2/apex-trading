package com.apextrade.risk;

import java.util.concurrent.atomic.AtomicReference;

/** Global halt. When engaged every new order is rejected; the OMS additionally mass-cancels working orders. */
public final class KillSwitch {
    private final AtomicReference<String> reason = new AtomicReference<>();

    public void engage(String why) {
        reason.set(why == null || why.isBlank() ? "unspecified" : why);
    }

    public void reset() {
        reason.set(null);
    }

    public boolean isEngaged() {
        return reason.get() != null;
    }

    public String reason() {
        return reason.get();
    }
}
