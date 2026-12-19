package com.team_monk.backend.service;

import com.team_monk.backend.dto.ComponentHealth;
import com.team_monk.backend.dto.HealthResponse;
import com.team_monk.backend.dto.HealthStatus;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class HealthServiceTest {

    private static final ZoneOffset IST = ZoneOffset.ofHoursMinutes(5, 30);
    private static final Instant START = Instant.parse("2026-12-20T03:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-20T03:02:05Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW, IST);

    @Test
    void returnsUpWithUptimeAndTimestampWhenAllIndicatorsAreUp() {
        HealthIndicator app = new StubIndicator("application", ComponentHealth.up());
        HealthIndicator weather = new StubIndicator("weather", ComponentHealth.up(Map.of("provider", "open-meteo")));

        HealthService service = new HealthService(List.of(app, weather), "backend", FIXED_CLOCK, START);

        HealthResponse response = service.getHealth();

        assertThat(response.status()).isEqualTo(HealthStatus.UP);
        assertThat(response.service()).isEqualTo("backend");
        assertThat(response.timestamp()).isEqualTo(OffsetDateTime.ofInstant(NOW, IST));
        assertThat(response.uptimeSeconds()).isEqualTo(125L);
        assertThat(response.checks()).containsKeys("application", "weather");
        assertThat(response.checks().get("weather").status()).isEqualTo(HealthStatus.UP);
        assertThat(response.checks().get("weather").details()).containsEntry("provider", "open-meteo");
    }

    @Test
    void returnsDegradedWhenAnyIndicatorIsDegradedAndNoneAreDown() {
        HealthIndicator app = new StubIndicator("application", ComponentHealth.up());
        HealthIndicator railway = new StubIndicator(
                "railwayProvider",
                ComponentHealth.degraded(Map.of("mode", "sample-fallback"))
        );

        HealthService service = new HealthService(List.of(app, railway), "backend", FIXED_CLOCK, START);

        HealthResponse response = service.getHealth();

        assertThat(response.status()).isEqualTo(HealthStatus.DEGRADED);
        assertThat(response.checks().get("railwayProvider").status()).isEqualTo(HealthStatus.DEGRADED);
    }

    @Test
    void returnsDownWhenAnyIndicatorIsDown() {
        HealthIndicator degraded = new StubIndicator("weather", ComponentHealth.degraded(Map.of()));
        HealthIndicator down = new StubIndicator("database", ComponentHealth.down(Map.of("reason", "unreachable")));

        HealthService service = new HealthService(List.of(degraded, down), "backend", FIXED_CLOCK, START);

        HealthResponse response = service.getHealth();

        assertThat(response.status()).isEqualTo(HealthStatus.DOWN);
        assertThat(response.checks().get("database").status()).isEqualTo(HealthStatus.DOWN);
    }

    @Test
    void marksThrowingIndicatorAsDownWithoutLeakingExceptionMessage() {
        HealthIndicator broken = new HealthIndicator() {
            @Override
            public String name() {
                return "externalCheck";
            }

            @Override
            public ComponentHealth check() {
                throw new IllegalStateException("secret-connection-string-leak");
            }
        };

        HealthService service = new HealthService(List.of(broken), "backend", FIXED_CLOCK, START);

        HealthResponse response = service.getHealth();

        assertThat(response.status()).isEqualTo(HealthStatus.DOWN);
        ComponentHealth check = response.checks().get("externalCheck");
        assertThat(check.status()).isEqualTo(HealthStatus.DOWN);
        assertThat(check.details()).containsEntry("error", "IllegalStateException");
        assertThat(check.details().toString()).doesNotContain("secret-connection-string-leak");
    }

    private record StubIndicator(String name, ComponentHealth check) implements HealthIndicator {
    }
}
