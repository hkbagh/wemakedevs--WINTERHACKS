package com.latepass.service;

import java.time.OffsetDateTime;

public record RiskInput(
        OffsetDateTime scheduledArrival,
        Integer expectedDelayMinutes,      // null = no delay information
        OffsetDateTime connectingDeparture,
        int transferMinutes,
        OffsetDateTime dataUpdatedAt,      // when the delay information was last updated; null = unknown
        OffsetDateTime now) {}
