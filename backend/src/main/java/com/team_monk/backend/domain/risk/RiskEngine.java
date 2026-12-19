package com.team_monk.backend.domain.risk;

import com.team_monk.backend.domain.model.DataFreshness;
import com.team_monk.backend.domain.model.RiskStatus;

import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * Deterministic rule-based connection risk calculator.
 *
 * <pre>
 * Usable Buffer    = Connecting Departure - Scheduled Arrival - Transfer Time
 * Remaining Buffer = Usable Buffer - max(0, Expected Delay)
 * </pre>
 */
public class RiskEngine {

    private final int safeMinutes;
    private final int warningMinutes;
    private final int maxStatusAgeMinutes;

    public RiskEngine(int safeMinutes, int warningMinutes, int maxStatusAgeMinutes) {
        this.safeMinutes = safeMinutes;
        this.warningMinutes = warningMinutes;
        this.maxStatusAgeMinutes = maxStatusAgeMinutes;
    }

    public RiskResult evaluate(RiskInput input) {
        long usable = Duration.between(input.scheduledArrival(), input.connectingDeparture()).toMinutes()
                - input.transferMinutes();

        if (input.expectedDelayMinutes() == null || input.dataUpdatedAt() == null) {
            return new RiskResult(
                    RiskStatus.UNKNOWN,
                    usable,
                    null,
                    null,
                    null,
                    DataFreshness.MISSING,
                    "Required train status data is unavailable, so connection risk cannot be estimated reliably. "
                            + "Scheduled usable buffer is " + usable + " min."
            );
        }

        long ageMinutes = Math.max(0L, Duration.between(input.dataUpdatedAt(), input.now()).toMinutes());
        if (ageMinutes > maxStatusAgeMinutes) {
            return new RiskResult(
                    RiskStatus.UNKNOWN,
                    usable,
                    input.expectedDelayMinutes(),
                    null,
                    null,
                    DataFreshness.STALE,
                    "Train status is " + ageMinutes + " min old (limit " + maxStatusAgeMinutes
                            + " min), so it is treated as uncertain rather than assuming on-time arrival."
            );
        }

        DataFreshness freshness = ageMinutes > (maxStatusAgeMinutes / 2L)
                ? DataFreshness.AGING
                : DataFreshness.FRESH;

        // Early services are clamped so ahead-of-schedule estimates never inflate transfer margin.
        int delay = Math.max(0, input.expectedDelayMinutes());
        OffsetDateTime expectedArrival = input.scheduledArrival().plusMinutes(delay);
        long remaining = usable - delay;

        RiskStatus status;
        String reason;
        if (expectedArrival.isAfter(input.connectingDeparture())) {
            status = RiskStatus.MISSED;
            reason = "Estimated arrival is after the connecting service departure.";
        } else if (remaining >= safeMinutes) {
            status = RiskStatus.SAFE;
            reason = "At least " + safeMinutes + " min of buffer remains.";
        } else if (remaining >= warningMinutes) {
            status = RiskStatus.WARNING;
            reason = "Remaining buffer is tight (" + warningMinutes + "-" + (safeMinutes - 1) + " min).";
        } else {
            status = RiskStatus.HIGH_RISK;
            reason = "Remaining buffer is below " + warningMinutes + " min, leaving insufficient transfer time.";
        }

        String explanation = "Scheduled gap minus " + input.transferMinutes() + " min transfer = " + usable
                + " min usable buffer. Expected delay " + delay + " min leaves " + remaining + " min. " + reason;

        return new RiskResult(status, usable, delay, remaining, expectedArrival, freshness, explanation);
    }
}
