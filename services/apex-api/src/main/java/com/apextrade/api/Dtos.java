package com.apextrade.api;

import java.math.BigDecimal;
import java.util.List;

/** JSON wire types. Prices are decimal numbers (not E4) so the UI can render them directly. */
public final class Dtos {
    private Dtos() {}

    public record QuoteDto(
            String sym, String name, double bid, double ask, double open, long adv, double tick, int decimals) {}

    public record OrderDto(
            String id,
            String time,
            String side,
            String symbol,
            long qty,
            long filled,
            double price,
            double avgPx,
            String type,
            String venue,
            String account,
            String status,
            String rejectReason) {}

    public record AuditDto(long seq, String time, String type, String orderId, String detail, String hash) {}

    public record LimitsDto(long maxNotionalUsd, long maxQty, long collarBps, long maxAdvBps) {}

    public record StateDto(
            List<QuoteDto> quotes,
            List<OrderDto> orders,
            List<AuditDto> audit,
            boolean killed,
            String killReason,
            boolean auditVerified,
            long auditCount,
            LimitsDto limits) {}

    public record SubmitRequest(
            String clientOrderId,
            String account,
            String symbol,
            String side,
            long quantity,
            String type,
            BigDecimal limitPrice,
            String venue,
            String tif) {}

    public record CheckDto(String rule, boolean passed, String detail) {}

    public record SubmitResponse(
            String orderId, String status, boolean duplicate, String rejectReason, List<CheckDto> checks) {}
}
