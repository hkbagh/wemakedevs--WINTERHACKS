package com.latepass.service;

import com.latepass.model.RiskStatus;

import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * The decision logic of Late Pass (plan section 10). Plain Java, no framework, so it is trivially testable.
 *
 *   usable buffer    = connecting departure - scheduled arrival - transfer time
 *   remaining buffer = usable buffer - expected delay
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

    public RiskResult evaluate(RiskInput in) {
        long usable = Duration.between(in.scheduledArrival(), in.connectingDeparture()).toMinutes() - in.transferMinutes();

        if (in.expectedDelayMinutes() == null || in.dataUpdatedAt() == null) {
            return new RiskResult(RiskStatus.UNKNOWN, usable, null, null, null, false,
                    "No train status is available, so the connection cannot be assessed responsibly. "
                            + "Scheduled spare time before the transfer is " + usable + " min.");
        }

        long ageMinutes = Duration.between(in.dataUpdatedAt(), in.now()).toMinutes();
        if (ageMinutes > maxStatusAgeMinutes) {
            return new RiskResult(RiskStatus.UNKNOWN, usable, in.expectedDelayMinutes(), null, null, true,
                    "The latest train status is " + ageMinutes + " min old (limit " + maxStatusAgeMinutes
                            + " min), so it is treated as uncertain rather than as proof that the train is on time.");
        }

        int delay = Math.max(0, in.expectedDelayMinutes());   // an early train is never counted as extra buffer
        OffsetDateTime expectedArrival = in.scheduledArrival().plusMinutes(delay);
        long remaining = usable - delay;

        RiskStatus status;
        String why;
        if (expectedArrival.isAfter(in.connectingDeparture())) {
            status = RiskStatus.MISSED;
            why = "The train is expected to arrive after the connecting service departs.";
        } else if (remaining >= safeMinutes) {
            status = RiskStatus.SAFE;
            why = "At least " + safeMinutes + " min of spare time remains.";
        } else if (remaining >= warningMinutes) {
            status = RiskStatus.WARNING;
            why = "Spare time is between " + warningMinutes + " and " + (safeMinutes - 1) + " min.";
        } else {
            status = RiskStatus.HIGH_RISK;
            why = "Spare time is below " + warningMinutes + " min, which is too little to transfer reliably.";
        }

        String explanation = "Scheduled gap minus " + in.transferMinutes() + " min transfer = " + usable
                + " min usable buffer. Expected delay " + delay + " min leaves " + remaining + " min. " + why;
        return new RiskResult(status, usable, delay, remaining, expectedArrival, false, explanation);
    }
}
