package com.team_monk.backend.dto;

import java.util.Map;

/**
 * Health result for an individual subsystem or external integration check.
 */
public record ComponentHealth(
        HealthStatus status,
        Map<String, Object> details
) {
    public ComponentHealth {
        details = details == null ? Map.of() : Map.copyOf(details);
    }

    public static ComponentHealth up() {
        return new ComponentHealth(HealthStatus.UP, Map.of());
    }

    public static ComponentHealth up(Map<String, Object> details) {
        return new ComponentHealth(HealthStatus.UP, details);
    }

    public static ComponentHealth degraded(Map<String, Object> details) {
        return new ComponentHealth(HealthStatus.DEGRADED, details);
    }

    public static ComponentHealth down(Map<String, Object> details) {
        return new ComponentHealth(HealthStatus.DOWN, details);
    }
}
