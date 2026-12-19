package com.latepass.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "latepass")
public record AppProperties(
        String zone,
        String storage,
        Cors cors,
        Risk risk,
        Fog fog,
        Pass pass,
        Aws aws,
        Weather weather,
        Sample sample,
        RateLimit rateLimit) {

    public record Cors(List<String> allowedOrigins) {}
    public record Risk(int safeMinutes, int warningMinutes, int maxStatusAgeMinutes) {}
    public record Fog(int visibilityMeters, int delayMinutes) {}
    public record Pass(String signingSecret, String frontendBaseUrl) {}
    public record Aws(String region, String snsTopicArn, boolean autoCreateTables, String tablePrefix) {}
    public record Weather(boolean liveEnabled, int timeoutMillis, int cacheMinutes) {}
    public record Sample(boolean genericFallback, int defaultNormalDelayMinutes, int sampleVisibilityMeters) {}
    public record RateLimit(int requestsPerMinute) {}
}
