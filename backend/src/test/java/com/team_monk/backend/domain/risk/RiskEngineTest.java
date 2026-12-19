package com.team_monk.backend.domain.risk;

import com.team_monk.backend.domain.model.DataFreshness;
import com.team_monk.backend.domain.model.RiskStatus;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class RiskEngineTest {

    private static final ZoneOffset IST = ZoneOffset.ofHoursMinutes(5, 30);
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 20, 9, 30, 0, 0, IST);
    private static final OffsetDateTime ARRIVAL = OffsetDateTime.of(2026, 12, 20, 10, 0, 0, 0, IST);
    private static final OffsetDateTime DEPARTURE = OffsetDateTime.of(2026, 12, 20, 11, 0, 0, 0, IST);

    private final RiskEngine engine = new RiskEngine(30, 10, 30);

    @Test
    void returnsSafeWhenSufficientBufferRemains() {
        RiskResult result = engine.evaluate(new RiskInput(ARRIVAL, DEPARTURE, 15, 0, NOW.minusMinutes(5), NOW));

        assertThat(result.status()).isEqualTo(RiskStatus.SAFE);
        assertThat(result.usableBufferMinutes()).isEqualTo(45L);
        assertThat(result.remainingBufferMinutes()).isEqualTo(45L);
        assertThat(result.dataFreshness()).isEqualTo(DataFreshness.FRESH);
    }

    @Test
    void returnsWarningWhenRemainingBufferIsBetween10And29Minutes() {
        RiskResult result = engine.evaluate(new RiskInput(ARRIVAL, DEPARTURE, 15, 25, NOW.minusMinutes(18), NOW));

        assertThat(result.status()).isEqualTo(RiskStatus.WARNING);
        assertThat(result.remainingBufferMinutes()).isEqualTo(20L);
        assertThat(result.dataFreshness()).isEqualTo(DataFreshness.AGING);
    }

    @Test
    void returnsHighRiskForSambalpurDelhiJaipurExampleWhenDelayExceedsUsableBufferBeforeDeparture() {
        // Scheduled gap 60m - 15m transfer = 45m usable buffer; 50m delay => -5m remaining buffer
        RiskResult result = engine.evaluate(new RiskInput(ARRIVAL, DEPARTURE, 15, 50, NOW.minusMinutes(3), NOW));

        assertThat(result.status()).isEqualTo(RiskStatus.HIGH_RISK);
        assertThat(result.usableBufferMinutes()).isEqualTo(45L);
        assertThat(result.remainingBufferMinutes()).isEqualTo(-5L);
        assertThat(result.expectedArrival()).isEqualTo(ARRIVAL.plusMinutes(50));
    }

    @Test
    void returnsMissedWhenExpectedArrivalIsAfterConnectingDeparture() {
        RiskResult result = engine.evaluate(new RiskInput(ARRIVAL, DEPARTURE, 15, 75, NOW.minusMinutes(2), NOW));

        assertThat(result.status()).isEqualTo(RiskStatus.MISSED);
        assertThat(result.remainingBufferMinutes()).isEqualTo(-30L);
        assertThat(result.expectedArrival()).isEqualTo(ARRIVAL.plusMinutes(75));
    }

    @Test
    void returnsUnknownWhenDelayOrTimestampIsMissing() {
        RiskResult result = engine.evaluate(new RiskInput(ARRIVAL, DEPARTURE, 15, null, null, NOW));

        assertThat(result.status()).isEqualTo(RiskStatus.UNKNOWN);
        assertThat(result.dataFreshness()).isEqualTo(DataFreshness.MISSING);
        assertThat(result.remainingBufferMinutes()).isNull();
    }

    @Test
    void returnsUnknownWhenTrainStatusIsStaleBeyondThreshold() {
        RiskResult result = engine.evaluate(new RiskInput(ARRIVAL, DEPARTURE, 15, 0, NOW.minusMinutes(45), NOW));

        assertThat(result.status()).isEqualTo(RiskStatus.UNKNOWN);
        assertThat(result.dataFreshness()).isEqualTo(DataFreshness.STALE);
    }

    @Test
    void clampsNegativeDelayToZeroSoEarlyTrainsNeverInflateBuffer() {
        RiskResult result = engine.evaluate(new RiskInput(ARRIVAL, DEPARTURE, 15, -15, NOW.minusMinutes(2), NOW));

        assertThat(result.status()).isEqualTo(RiskStatus.SAFE);
        assertThat(result.expectedDelayMinutes()).isEqualTo(0);
        assertThat(result.remainingBufferMinutes()).isEqualTo(45L);
    }
}
