package com.latepass.service;

import com.latepass.model.RiskStatus;

import java.time.OffsetDateTime;

public record RiskResult(
        RiskStatus status,
        long usableBufferMinutes,
        Integer expectedDelayMinutes,
        Long remainingBufferMinutes,
        OffsetDateTime expectedArrival,
        boolean dataStale,
        String explanation) {}
