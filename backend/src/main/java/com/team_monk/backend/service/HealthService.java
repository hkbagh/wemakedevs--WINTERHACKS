package com.team_monk.backend.service;

import com.team_monk.backend.dto.ComponentHealth;
import com.team_monk.backend.dto.HealthResponse;
import com.team_monk.backend.dto.HealthStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregates registered {@link HealthIndicator} checks into an overall service health report.
 */
@Service
public class HealthService {

    private final List<HealthIndicator> indicators;
    private final String serviceName;
    private final Clock clock;
    private final Instant applicationStartTime;

    public HealthService(
            List<HealthIndicator> indicators,
            @Value("${spring.application.name:late-pass-backend}") String serviceName,
            Clock clock,
            Instant applicationStartTime
    ) {
        this.indicators = indicators == null ? List.of() : List.copyOf(indicators);
        this.serviceName = serviceName;
        this.clock = clock;
        this.applicationStartTime = applicationStartTime;
    }

    /**
     * Runs all registered health indicators and computes overall service status and uptime.
     */
    public HealthResponse getHealth() {
        Map<String, ComponentHealth> checks = new LinkedHashMap<>();
        HealthStatus overall = HealthStatus.UP;

        for (HealthIndicator indicator : indicators) {
            ComponentHealth result = evaluateSafely(indicator);
            checks.put(indicator.name(), result);
            overall = combine(overall, result.status());
        }

        long uptimeSeconds = Math.max(0L, Duration.between(applicationStartTime, clock.instant()).getSeconds());
        return new HealthResponse(
                overall,
                serviceName,
                OffsetDateTime.now(clock),
                uptimeSeconds,
                checks
        );
    }

    private ComponentHealth evaluateSafely(HealthIndicator indicator) {
        try {
            ComponentHealth result = indicator.check();
            return result != null ? result : ComponentHealth.down(Map.of("error", "NullHealthResult"));
        } catch (RuntimeException ex) {
            // Expose only the exception type so internal connection strings or stack traces never leak.
            return ComponentHealth.down(Map.of("error", ex.getClass().getSimpleName()));
        }
    }

    private HealthStatus combine(HealthStatus current, HealthStatus candidate) {
        if (current == HealthStatus.DOWN || candidate == HealthStatus.DOWN) {
            return HealthStatus.DOWN;
        }
        if (current == HealthStatus.DEGRADED || candidate == HealthStatus.DEGRADED) {
            return HealthStatus.DEGRADED;
        }
        return HealthStatus.UP;
    }
}
