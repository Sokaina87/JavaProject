package com.cyberguard.model;

public enum RiskLevel {
    LOW, MEDIUM, HIGH, CRITICAL;

    public static RiskLevel fromScore(int score) {
        if (score >= 80) return CRITICAL;
        if (score >= 55) return HIGH;
        if (score >= 30) return MEDIUM;
        return LOW;
    }

    public static RiskLevel fromCvss(double cvss) {
        if (cvss >= 9.0) return CRITICAL;
        if (cvss >= 7.0) return HIGH;
        if (cvss >= 4.0) return MEDIUM;
        return LOW;
    }
}
