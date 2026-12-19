package com.latepass.service;

import com.latepass.model.RiskStatus;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.*;

class RiskEngineTest {
    private final RiskEngine engine = new RiskEngine(30, 10, 30);
    private final OffsetDateTime arrival = OffsetDateTime.parse("2026-12-21T10:00:00+05:30");
    private final OffsetDateTime departure = OffsetDateTime.parse("2026-12-21T11:00:00+05:30");
    private final OffsetDateTime now = OffsetDateTime.parse("2026-12-21T08:00:00+05:30");

    private RiskResult run(Integer delay, OffsetDateTime updatedAt) {
        return engine.evaluate(new RiskInput(arrival, delay, departure, 15, updatedAt, now));
    }

    @Test void noDelayIsSafe() {
        RiskResult r = run(0, now);
        assertEquals(RiskStatus.SAFE, r.status());
        assertEquals(45, r.usableBufferMinutes());
        assertEquals(45, r.remainingBufferMinutes());
    }

    @Test void smallRemainingBufferIsWarning() {
        RiskResult r = run(25, now);              // 45 - 25 = 20
        assertEquals(RiskStatus.WARNING, r.status());
        assertEquals(20, r.remainingBufferMinutes());
    }

    @Test void planExampleFiftyMinuteDelayIsHighRisk() {
        RiskResult r = run(50, now);              // 45 - 50 = -5, arrives 10:50 (before 11:00)
        assertEquals(RiskStatus.HIGH_RISK, r.status());
        assertEquals(-5, r.remainingBufferMinutes());
        assertEquals(OffsetDateTime.parse("2026-12-21T10:50:00+05:30"), r.expectedArrival());
    }

    @Test void arrivalAfterDepartureIsMissed() {
        RiskResult r = run(75, now);              // arrives 11:15
        assertEquals(RiskStatus.MISSED, r.status());
        assertEquals(-30, r.remainingBufferMinutes());
    }

    @Test void thresholdBoundaries() {
        assertEquals(RiskStatus.SAFE, run(15, now).status());        // remaining exactly 30
        assertEquals(RiskStatus.WARNING, run(16, now).status());     // 29
        assertEquals(RiskStatus.WARNING, run(35, now).status());     // exactly 10
        assertEquals(RiskStatus.HIGH_RISK, run(36, now).status());   // 9
    }

    @Test void missingStatusIsUnknown() {
        RiskResult r = run(null, null);
        assertEquals(RiskStatus.UNKNOWN, r.status());
        assertNull(r.remainingBufferMinutes());
    }

    @Test void staleStatusIsUnknownNotSafe() {
        RiskResult r = run(0, now.minusMinutes(31));
        assertEquals(RiskStatus.UNKNOWN, r.status());
        assertTrue(r.dataStale());
        assertEquals(RiskStatus.SAFE, run(0, now.minusMinutes(30)).status());   // exactly at the limit is still usable
    }

    @Test void earlyTrainIsNotCountedAsExtraBuffer() {
        assertEquals(45, run(-10, now).remainingBufferMinutes());
    }

    @Test void transferTimeLongerThanGapIsHighRisk() {
        RiskResult r = engine.evaluate(new RiskInput(arrival, 0, arrival.plusMinutes(20), 30, now, now));
        assertEquals(RiskStatus.HIGH_RISK, r.status());
        assertEquals(-10, r.remainingBufferMinutes());
    }
}
