package com.apextrade.oms;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.function.LongSupplier;

/** In-memory audit log where each event commits to its predecessor via SHA-256 (tamper-evident). */
public final class HashChainedAuditLog implements AuditLog {
    private static final String GENESIS = "0".repeat(64);

    private final LongSupplier nanoClock;
    private final List<AuditEvent> events = new ArrayList<>();

    public HashChainedAuditLog(LongSupplier nanoClock) {
        this.nanoClock = nanoClock;
    }

    @Override
    public synchronized AuditEvent append(String type, String orderId, String detail) {
        String prev = events.isEmpty() ? GENESIS : events.get(events.size() - 1).hash();
        long seq = events.size() + 1L;
        long ts = nanoClock.getAsLong();
        AuditEvent e = new AuditEvent(seq, ts, type, orderId, detail, prev, hash(seq, ts, type, orderId, detail, prev));
        events.add(e);
        return e;
    }

    @Override
    public synchronized List<AuditEvent> events() {
        return List.copyOf(events);
    }

    @Override
    public synchronized boolean verify() {
        String prev = GENESIS;
        for (AuditEvent e : events) {
            if (!e.prevHash().equals(prev)
                    || !e.hash().equals(hash(e.seq(), e.timestampNanos(), e.type(), e.orderId(), e.detail(), prev))) {
                return false;
            }
            prev = e.hash();
        }
        return true;
    }

    private static String hash(long seq, long ts, String type, String orderId, String detail, String prev) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            String payload = seq + "|" + ts + "|" + type + "|" + orderId + "|" + detail + "|" + prev;
            return HexFormat.of().formatHex(md.digest(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
