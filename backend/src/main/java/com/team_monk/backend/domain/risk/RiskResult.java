package com.team_monk.backend.domain.risk;

import com.team_monk.backend.domain.model.DataFreshness;
import com.team_monk.backend.domain.model.RiskStatus;

import java.time.OffsetDateTime;

/**
 * Deterministic calculation output produced by {@link RiskEngine}.
 */
public record RiskResult(
        RiskStatus status,
        long usableBufferMinutes,
        Integer expectedDelayMinutes,
        Long remainingBufferMinutes,
        OffsetDateTime expectedArrival,
        DataFreshness dataFreshness,
        String explanation
) {
}
