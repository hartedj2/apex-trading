package com.apextrade.oms;

public record AuditEvent(
        long seq, long timestampNanos, String type, String orderId, String detail, String prevHash, String hash) {}
