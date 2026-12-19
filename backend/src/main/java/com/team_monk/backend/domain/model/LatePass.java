package com.team_monk.backend.domain.model;

import java.time.OffsetDateTime;

/**
 * Immutable digital Late Pass disruption record persisted for QR verification.
 */
public record LatePass(
        String passId,
        String journeyId,
        String origin,
        String transferStation,
        String destination,
        String serviceNumber,
        String station,
        int reportedDelayMinutes,
        String reportedReason,
        String source,
        String sourceType,
        OffsetDateTime sourceUpdatedAt,
        OffsetDateTime generatedAt,
        boolean simulation,
        RiskStatus riskStatus,
        String integrityHash
) {
    public LatePass withIntegrityHash(String hash) {
        return new LatePass(
                passId, journeyId, origin, transferStation, destination, serviceNumber, station,
                reportedDelayMinutes, reportedReason, source, sourceType, sourceUpdatedAt, generatedAt,
                simulation, riskStatus, hash
        );
    }

    public LatePass withReportedDelayMinutes(int newDelayMinutes) {
        return new LatePass(
                passId, journeyId, origin, transferStation, destination, serviceNumber, station,
                newDelayMinutes, reportedReason, source, sourceType, sourceUpdatedAt, generatedAt,
                simulation, riskStatus, integrityHash
        );
    }
}
