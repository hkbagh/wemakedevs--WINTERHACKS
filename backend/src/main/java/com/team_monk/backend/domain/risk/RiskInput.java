package com.team_monk.backend.domain.risk;

import java.time.OffsetDateTime;

/**
 * Immutable input parameters for connection risk evaluation.
 */
public record RiskInput(
        OffsetDateTime scheduledArrival,
        OffsetDateTime connectingDeparture,
        int transferMinutes,
        Integer expectedDelayMinutes,
        OffsetDateTime dataUpdatedAt,
        OffsetDateTime now
) {
}
