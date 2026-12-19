package com.team_monk.backend.dto;

/**
 * Operational health state for the service and its individual components.
 */
public enum HealthStatus {
    UP,
    DEGRADED,
    DOWN
}
