package com.apextrade.risk;

import java.util.List;
import java.util.stream.Collectors;

public record RiskDecision(boolean approved, List<RiskCheckResult> results) {

    public RiskDecision {
        results = List.copyOf(results);
    }

    public static RiskDecision of(List<RiskCheckResult> results) {
        return new RiskDecision(results.stream().allMatch(RiskCheckResult::passed), results);
    }

    public List<RiskCheckResult> failures() {
        return results.stream().filter(r -> !r.passed()).toList();
    }

    public String rejectionReason() {
        return failures().stream().map(r -> r.rule() + ": " + r.detail()).collect(Collectors.joining("; "));
    }
}
