package com.apextrade.oms;

import com.apextrade.domain.Order;
import com.apextrade.risk.RiskDecision;

/**
 * @param decision the risk decision, or {@code null} when {@code duplicate} is true
 * @param duplicate true when the client order id was already known (idempotent replay)
 */
public record SubmitResult(Order order, RiskDecision decision, boolean duplicate) {}
