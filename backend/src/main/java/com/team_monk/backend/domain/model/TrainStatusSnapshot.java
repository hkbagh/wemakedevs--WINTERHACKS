package com.team_monk.backend.domain.model;

import java.time.OffsetDateTime;

/**
 * Snapshot of a train or bus running status from a provider or sample dataset.
 */
public record TrainStatusSnapshot(
        String serviceNumber,
        String serviceName,
        boolean available,
        Integer delayMinutes,
        String reason,
        String source,
        String sourceType,
        boolean simulated,
        OffsetDateTime updatedAt
) {
}
