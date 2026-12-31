package com.apextrade.oms;

import java.util.List;

/** Append-only audit trail. The production implementation sinks to Kafka and S3 Object Lock (WORM). */
public interface AuditLog {
    AuditEvent append(String type, String orderId, String detail);

    List<AuditEvent> events();

    /** Recomputes the hash chain; false means the log was tampered with. */
    boolean verify();
}
