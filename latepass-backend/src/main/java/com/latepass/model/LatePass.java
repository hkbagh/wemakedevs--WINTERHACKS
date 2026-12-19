package com.latepass.model;

import java.time.OffsetDateTime;

public record LatePass(
        String passId,
        String journeyId,
        String origin,
        String transferStation,
        String destination,
        String serviceNumber,
        String station,
        Integer reportedDelayMinutes,
        String reportedReason,
        String source,
        String sourceType,            // SAMPLE | SIMULATION | LIVE
        OffsetDateTime sourceUpdatedAt,
        OffsetDateTime generatedAt,
        boolean simulation,
        RiskStatus riskStatus,
        String integrityHash) {

    public LatePass withIntegrityHash(String hash) {
        return new LatePass(passId, journeyId, origin, transferStation, destination, serviceNumber, station,
                reportedDelayMinutes, reportedReason, source, sourceType, sourceUpdatedAt, generatedAt, simulation,
                riskStatus, hash);
    }

    public LatePass withReportedDelayMinutes(Integer delay) {
        return new LatePass(passId, journeyId, origin, transferStation, destination, serviceNumber, station,
                delay, reportedReason, source, sourceType, sourceUpdatedAt, generatedAt, simulation,
                riskStatus, integrityHash);
    }
}
