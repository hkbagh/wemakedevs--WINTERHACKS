package com.team_monk.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Strongly typed application configuration bound from {@code app.*} properties.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Storage storage,
        Cors cors,
        Risk risk,
        Simulation simulation,
        Weather weather,
        Railway railway,
        Pass pass,
        RateLimit rateLimit,
        Monitor monitor,
        Aws aws
) {
    public record Storage(String mode) {
    }

    public record Cors(List<String> allowedOrigins) {
        public Cors {
            allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
        }
    }

    public record Risk(int safeMinutes, int warningMinutes, int maxStatusAgeMinutes) {
    }

    public record Simulation(int fogVisibilityMeters, int defaultFogDelayMinutes) {
    }

    public record Weather(String baseUrl, int timeoutMs, String timezone) {
    }

    public record Railway(String liveUrl, String apiKey, int timeoutMs) {
    }

    public record Pass(String frontendBaseUrl, String signingSecret, boolean requireExplicitSecret) {
    }

    public record RateLimit(int maxRequestsPerMinute, int maxTrackedClients) {
    }

    public record Monitor(String secret) {
    }

    public record Aws(String region, DynamoDb dynamodb, Sns sns) {
        public record DynamoDb(
                String endpointOverride,
                boolean autoCreateTables,
                String journeysTable,
                String journeyUpdatesTable,
                String passesTable,
                String notificationStateTable
        ) {
        }

        public record Sns(boolean enabled, String topicArn, String endpointOverride) {
        }
    }
}
