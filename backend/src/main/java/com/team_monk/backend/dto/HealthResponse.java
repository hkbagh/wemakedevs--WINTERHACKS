package com.team_monk.backend.dto;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Top-level payload returned by {@code GET /health} and {@code GET /api/health}.
 */
public record HealthResponse(
        HealthStatus status,
        String service,
        OffsetDateTime timestamp,
        long uptimeSeconds,
        Map<String, ComponentHealth> checks
) {
    public HealthResponse {
        checks = checks == null ? Map.of() : Map.copyOf(checks);
    }
}
