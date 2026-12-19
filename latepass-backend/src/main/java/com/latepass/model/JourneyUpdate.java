package com.latepass.model;

import java.time.OffsetDateTime;

/** One entry in a journey's status history (DynamoDB "JourneyUpdates"). */
public record JourneyUpdate(
        String journeyId,
        OffsetDateTime updateTimestamp,
        OffsetDateTime expectedArrival,
        Integer delayMinutes,
        Long remainingBufferMinutes,
        Integer visibilityMeters,
        String trainSource,
        String weatherSource,
        boolean dataFresh,
        RiskStatus riskStatus,
        boolean simulation) {}
