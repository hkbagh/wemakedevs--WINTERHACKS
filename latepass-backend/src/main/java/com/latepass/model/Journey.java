package com.latepass.model;

import java.time.OffsetDateTime;

public record Journey(
        String journeyId,
        String origin,
        String transferStation,
        String destination,
        Leg firstLeg,
        Leg connectingLeg,
        int transferMinutes,
        RiskStatus currentRiskStatus,
        RiskStatus lastNotifiedStatus,
        OffsetDateTime lastNotifiedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public Journey withRisk(RiskStatus status, OffsetDateTime now) {
        return new Journey(journeyId, origin, transferStation, destination, firstLeg, connectingLeg, transferMinutes,
                status, lastNotifiedStatus, lastNotifiedAt, createdAt, now);
    }

    public Journey withNotified(RiskStatus status, OffsetDateTime now) {
        return new Journey(journeyId, origin, transferStation, destination, firstLeg, connectingLeg, transferMinutes,
                currentRiskStatus, status, now, createdAt, updatedAt);
    }
}
