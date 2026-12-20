package com.team_monk.backend.domain.risk;

import com.team_monk.backend.domain.model.DataFreshness;
import com.team_monk.backend.domain.model.RiskStatus;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Deterministic multi-factor calculation output produced by {@link RiskEngine}.
 */
public record RiskResult(
        RiskStatus status,
        long usableBufferMinutes,
        Integer expectedDelayMinutes,
        Long remainingBufferMinutes,
        OffsetDateTime expectedArrival,
        DataFreshness dataFreshness,
        String explanation,
        int effectiveTransferMinutes,
        int weatherDelayMinutes,
        int stalenessBufferMinutes,
        Long effectiveRemainingBufferMinutes,
        int confidencePercent,
        int riskScore,
        List<RiskFactor> factors
) {
    public RiskResult {
        factors = factors == null ? List.of() : List.copyOf(factors);
    }

    public RiskResult(
            RiskStatus status,
            long usableBufferMinutes,
            Integer expectedDelayMinutes,
            Long remainingBufferMinutes,
            OffsetDateTime expectedArrival,
            DataFreshness dataFreshness,
            String explanation
    ) {
        this(
                status,
                usableBufferMinutes,
                expectedDelayMinutes,
                remainingBufferMinutes,
                expectedArrival,
                dataFreshness,
                explanation,
                0,
                0,
                0,
                remainingBufferMinutes,
                80,
                20,
                List.of()
        );
    }

    public record RiskFactor(
            String name,
            int impactMinutes,
            String severity,
            String detail
    ) {
    }
}
