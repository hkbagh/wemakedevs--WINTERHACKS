package com.team_monk.backend.domain.model;

/**
 * Connection risk classification produced by the rule-based risk engine.
 */
public enum RiskStatus {
    SAFE,
    WARNING,
    HIGH_RISK,
    MISSED,
    UNKNOWN
}
