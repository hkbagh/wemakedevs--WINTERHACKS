package com.team_monk.backend.domain.risk;

import com.team_monk.backend.domain.model.DataFreshness;
import com.team_monk.backend.domain.model.RiskStatus;
import com.team_monk.backend.domain.model.TransportType;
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

    @Test
    void multiFactorEngineCombinesIntermodalDenseFogAndAgingDriftPenalties() {
        // 60m gap, 15m transfer + 5m intermodal + 3m cutoff = 23m effective transfer
        // 12m reported delay + 15m dense fog (60m vis) + 4m aging drift (22m old) = 31m total delay
        // Effective margin = 60 - 23 - 31 = 6m => HIGH_RISK
        RiskResult result = engine.evaluate(new RiskInput(
                ARRIVAL,
                DEPARTURE,
                15,
                12,
                NOW.minusMinutes(22),
                NOW,
                TransportType.TRAIN,
                TransportType.BUS,
                60,
                9.0,
                96,
                45,
                true,
                "LIVE",
                false,
                true
        ));

        assertThat(result.status()).isEqualTo(RiskStatus.HIGH_RISK);
        assertThat(result.effectiveTransferMinutes()).isEqualTo(23);
        assertThat(result.weatherDelayMinutes()).isEqualTo(15);
        assertThat(result.stalenessBufferMinutes()).isEqualTo(4);
        assertThat(result.effectiveRemainingBufferMinutes()).isEqualTo(6L);
        assertThat(result.confidencePercent()).isLessThan(70);
        assertThat(result.riskScore()).isGreaterThanOrEqualTo(70);
        assertThat(result.factors()).extracting(RiskResult.RiskFactor::name)
                .contains("Reported delay", "Inter-modal transfer", "Dense fog hazard", "Aging feed drift");
    }

    @Test
    void multiFactorEngineAppliesNightTransferAndMissingWeatherUncertaintyPenalties() {
        OffsetDateTime nightArr = OffsetDateTime.of(2026, 12, 20, 2, 15, 0, 0, IST);
        OffsetDateTime nightDep = nightArr.plusMinutes(55);

        RiskResult result = engine.evaluate(new RiskInput(
                nightArr,
                nightDep,
                15,
                10,
                nightArr.minusMinutes(35),
                nightArr.minusMinutes(30),
                TransportType.TRAIN,
                TransportType.TRAIN,
                null,
                null,
                null,
                null,
                false,
                "SAMPLE",
                false,
                true
        ));

        // 55m gap - (15m + 5m night + 3m cutoff = 23m) - (10m + 5m missing weather = 15m) = 17m => WARNING
        assertThat(result.status()).isEqualTo(RiskStatus.WARNING);
        assertThat(result.effectiveTransferMinutes()).isEqualTo(23);
        assertThat(result.weatherDelayMinutes()).isEqualTo(5);
        assertThat(result.effectiveRemainingBufferMinutes()).isEqualTo(17L);
        assertThat(result.factors()).extracting(RiskResult.RiskFactor::name)
                .contains("Late-night transfer", "Weather unavailable");
    }

    @Test
    void multiFactorMissingTrainStatusStillSurfacesWeatherAndTransferHazards() {
        RiskResult result = engine.evaluate(new RiskInput(
                ARRIVAL,
                DEPARTURE,
                15,
                null,
                null,
                NOW,
                TransportType.TRAIN,
                TransportType.BUS,
                80,
                8.0,
                95,
                45,
                true,
                "LIVE",
                false,
                true
        ));

        assertThat(result.status()).isEqualTo(RiskStatus.UNKNOWN);
        assertThat(result.dataFreshness()).isEqualTo(DataFreshness.MISSING);
        assertThat(result.confidencePercent()).isLessThan(30);
        assertThat(result.riskScore()).isGreaterThanOrEqualTo(70);
        assertThat(result.factors()).extracting(RiskResult.RiskFactor::name)
                .contains("Missing train status", "Dense fog hazard", "Inter-modal transfer");
    }
}
