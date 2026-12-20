package com.team_monk.backend.domain.risk;

import com.team_monk.backend.domain.model.TransportType;

import java.time.OffsetDateTime;

/**
 * Immutable input parameters for multi-factor connection risk evaluation.
 */
public record RiskInput(
        OffsetDateTime scheduledArrival,
        OffsetDateTime connectingDeparture,
        int transferMinutes,
        Integer expectedDelayMinutes,
        OffsetDateTime dataUpdatedAt,
        OffsetDateTime now,
        TransportType firstLegType,
        TransportType connectingLegType,
        Integer visibilityMeters,
        Double temperatureC,
        Integer relativeHumidityPct,
        Integer weatherCode,
        boolean weatherAvailable,
        String sourceType,
        boolean simulation,
        boolean multiFactorEnabled
) {
    public RiskInput(
            OffsetDateTime scheduledArrival,
            OffsetDateTime connectingDeparture,
            int transferMinutes,
            Integer expectedDelayMinutes,
            OffsetDateTime dataUpdatedAt,
            OffsetDateTime now
    ) {
        this(
                scheduledArrival,
                connectingDeparture,
                transferMinutes,
                expectedDelayMinutes,
                dataUpdatedAt,
                now,
                null,
                null,
                null,
                null,
                null,
                null,
                true,
                "SAMPLE",
                false,
                false
        );
    }
}
