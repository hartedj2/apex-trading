package com.apextrade.risk;

public record RiskCheckResult(String rule, boolean passed, String detail) {

    public static RiskCheckResult pass(String rule, String detail) {
        return new RiskCheckResult(rule, true, detail);
    }

    public static RiskCheckResult fail(String rule, String detail) {
        return new RiskCheckResult(rule, false, detail);
    }
}
