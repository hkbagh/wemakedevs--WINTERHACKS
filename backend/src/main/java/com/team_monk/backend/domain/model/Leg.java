package com.team_monk.backend.domain.model;

import java.time.OffsetDateTime;

/**
 * Scheduled leg in a connecting journey (first leg arrival or connecting leg departure).
 */
public record Leg(
        TransportType serviceType,
        String serviceNumber,
        OffsetDateTime scheduledTime
) {
}
