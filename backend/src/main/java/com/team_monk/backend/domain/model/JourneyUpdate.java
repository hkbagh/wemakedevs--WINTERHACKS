package com.team_monk.backend.domain.model;

import java.time.OffsetDateTime;

/**
 * Timestamped risk evaluation snapshot stored in {@code JourneyUpdates}.
 */
public record JourneyUpdate(
        String journeyId,
        OffsetDateTime updateTimestamp,
        OffsetDateTime expectedArrival,
        Integer reportedDelayMinutes,
        Integer visibilityMeters,
        Double temperatureC,
        Integer humidityPct,
        String weatherSource,
        String source,
        DataFreshness dataFreshness,
        RiskStatus riskStatus,
        Long remainingBufferMinutes,
        boolean simulation
) {
}
