package com.team_monk.backend.service;

import com.team_monk.backend.dto.ComponentHealth;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Baseline readiness indicator confirming the Spring Boot application runtime is active.
 */
@Component
public class ApplicationHealthIndicator implements HealthIndicator {

    @Override
    public String name() {
        return "application";
    }

    @Override
    public ComponentHealth check() {
        return ComponentHealth.up(Map.of("javaVersion", Runtime.version().toString()));
    }
}
