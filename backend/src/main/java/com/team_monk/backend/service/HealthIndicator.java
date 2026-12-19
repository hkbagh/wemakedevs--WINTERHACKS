package com.team_monk.backend.service;

import com.team_monk.backend.dto.ComponentHealth;

/**
 * Extension point for subsystem health checks aggregated by {@link HealthService}.
 */
public interface HealthIndicator {

    /**
     * Unique component key surfaced under {@code checks} in {@code HealthResponse}.
     */
    String name();

    /**
     * Evaluates the current health of this component.
     */
    ComponentHealth check();
}
