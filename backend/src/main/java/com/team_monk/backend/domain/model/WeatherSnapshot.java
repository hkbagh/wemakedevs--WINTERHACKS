package com.team_monk.backend.domain.model;

import java.time.OffsetDateTime;

/**
 * Weather and visibility snapshot attributed to an external model or simulated demo input.
 */
public record WeatherSnapshot(
        String location,
        double latitude,
        double longitude,
        boolean available,
        Integer visibilityMeters,
        Double temperatureC,
        Integer relativeHumidityPct,
        Integer weatherCode,
        String observationType,
        String source,
        OffsetDateTime updatedAt,
        boolean simulated
) {
}
