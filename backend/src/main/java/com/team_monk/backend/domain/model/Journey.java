package com.team_monk.backend.domain.model;

import java.time.OffsetDateTime;

/**
 * Two-leg connecting journey monitored by Late Pass.
 */
public record Journey(
        String journeyId,
        String origin,
        String transferStation,
        String destination,
        Leg firstLeg,
        Leg connectingLeg,
        int transferTimeMinutes,
        boolean simulationEnabled,
        Integer simulatedDelayMinutes,
        Integer simulatedVisibilityMeters,
        RiskStatus currentRiskStatus,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public Journey withSimulation(boolean enabled, Integer delayMinutes, Integer visibilityMeters, OffsetDateTime at) {
        return new Journey(
                journeyId, origin, transferStation, destination, firstLeg, connectingLeg,
                transferTimeMinutes, enabled, delayMinutes, visibilityMeters, currentRiskStatus, createdAt, at
        );
    }

    public Journey withRiskStatus(RiskStatus status, OffsetDateTime at) {
        return new Journey(
                journeyId, origin, transferStation, destination, firstLeg, connectingLeg,
                transferTimeMinutes, simulationEnabled, simulatedDelayMinutes, simulatedVisibilityMeters,
                status, createdAt, at
        );
    }
}
