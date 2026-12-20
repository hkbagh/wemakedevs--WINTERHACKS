package com.team_monk.backend.domain.risk;

import com.team_monk.backend.domain.model.DataFreshness;
import com.team_monk.backend.domain.model.RiskStatus;
import com.team_monk.backend.domain.risk.RiskResult.RiskFactor;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Deterministic multi-factor connection risk and delay estimator.
 *
 * <p>Evaluates scheduled gaps, inter-modal and night transfer friction, minimum boarding cutoffs,
 * reported train delay, fog/weather propagation hazards, feed staleness drift, and missing-data penalties.
 */
public class RiskEngine {

    private static final Set<Integer> STORM_WEATHER_CODES = Set.of(63, 65, 81, 82, 95, 96, 99);

    private final int safeMinutes;
    private final int warningMinutes;
    private final int maxStatusAgeMinutes;

    public RiskEngine(int safeMinutes, int warningMinutes, int maxStatusAgeMinutes) {
        this.safeMinutes = safeMinutes;
        this.warningMinutes = warningMinutes;
        this.maxStatusAgeMinutes = maxStatusAgeMinutes;
    }

    public RiskResult evaluate(RiskInput input) {
        long scheduledGap = Duration.between(input.scheduledArrival(), input.connectingDeparture()).toMinutes();
        long usable = scheduledGap - input.transferMinutes();

        List<RiskFactor> factors = new ArrayList<>();
        TransferBreakdown transfer = computeTransferComplexity(input, factors);
        WeatherBreakdown weather = computeWeatherHazard(input, factors);

        if (input.expectedDelayMinutes() == null || input.dataUpdatedAt() == null) {
            factors.add(0, new RiskFactor(
                    "Missing train status",
                    0,
                    "HIGH",
                    "Live or sample arrival delay is unavailable; cannot assume on-time running."
            ));
            int confidence = computeConfidence(input, DataFreshness.MISSING);
            int riskScore = clamp(55 + (weather.hazardScore()) + (transfer.extraMinutes() > 0 ? 10 : 0), 0, 100);
            return new RiskResult(
                    RiskStatus.UNKNOWN,
                    usable,
                    null,
                    null,
                    null,
                    DataFreshness.MISSING,
                    "Required train status data is unavailable, so connection risk cannot be estimated reliably. "
                            + "Scheduled usable buffer is " + usable + " min (effective transfer "
                            + transfer.effectiveTransferMinutes() + " min).",
                    transfer.effectiveTransferMinutes(),
                    weather.delayMinutes(),
                    0,
                    null,
                    confidence,
                    riskScore,
                    factors
            );
        }

        long ageMinutes = Math.max(0L, Duration.between(input.dataUpdatedAt(), input.now()).toMinutes());
        if (ageMinutes > maxStatusAgeMinutes) {
            factors.add(0, new RiskFactor(
                    "Stale train feed",
                    0,
                    "HIGH",
                    "Train telemetry is " + ageMinutes + " min old (limit " + maxStatusAgeMinutes + " min)."
            ));
            int confidence = computeConfidence(input, DataFreshness.STALE);
            int riskScore = clamp(50 + weather.hazardScore() + (transfer.extraMinutes() > 0 ? 10 : 0), 0, 100);
            return new RiskResult(
                    RiskStatus.UNKNOWN,
                    usable,
                    input.expectedDelayMinutes(),
                    null,
                    null,
                    DataFreshness.STALE,
                    "Train status is " + ageMinutes + " min old (limit " + maxStatusAgeMinutes
                            + " min), so it is treated as uncertain rather than assuming on-time arrival.",
                    transfer.effectiveTransferMinutes(),
                    weather.delayMinutes(),
                    0,
                    null,
                    confidence,
                    riskScore,
                    factors
            );
        }

        DataFreshness freshness = ageMinutes > (maxStatusAgeMinutes / 2L)
                ? DataFreshness.AGING
                : DataFreshness.FRESH;

        int stalenessBuffer = 0;
        if (input.multiFactorEnabled() && freshness == DataFreshness.AGING) {
            stalenessBuffer = (int) Math.max(1, Math.ceil((ageMinutes - (maxStatusAgeMinutes / 2.0)) * 0.5));
            factors.add(new RiskFactor(
                    "Aging feed drift",
                    stalenessBuffer,
                    "MEDIUM",
                    "Feed is " + ageMinutes + " min old; added +" + stalenessBuffer + " min drift cushion."
            ));
        }

        // Early services are clamped so ahead-of-schedule estimates never inflate transfer margin.
        int reportedDelay = Math.max(0, input.expectedDelayMinutes());
        if (reportedDelay > 0) {
            factors.add(0, new RiskFactor(
                    input.simulation() ? "Simulated fog delay" : "Reported delay",
                    reportedDelay,
                    reportedDelay >= 30 ? "HIGH" : "MEDIUM",
                    (input.simulation() ? "Simulated " : "Current ") + "arriving delay of " + reportedDelay + " min."
            ));
        } else {
            factors.add(0, new RiskFactor(
                    "Reported delay",
                    0,
                    "LOW",
                    input.expectedDelayMinutes() < 0
                            ? "Running " + Math.abs(input.expectedDelayMinutes()) + " min early (clamped to 0 min)."
                            : "Arriving service currently on schedule."
            ));
        }

        int totalDelay = reportedDelay + weather.delayMinutes() + stalenessBuffer;
        OffsetDateTime expectedArrival = input.scheduledArrival().plusMinutes(totalDelay);
        long remaining = usable - reportedDelay;
        long effectiveRemaining = scheduledGap - transfer.effectiveTransferMinutes() - totalDelay;

        RiskStatus status;
        String reason;
        if (expectedArrival.isAfter(input.connectingDeparture())
                || input.scheduledArrival().plusMinutes(reportedDelay).isAfter(input.connectingDeparture())) {
            status = RiskStatus.MISSED;
            reason = "Estimated arrival is after the connecting service departure.";
        } else if (effectiveRemaining >= safeMinutes) {
            status = RiskStatus.SAFE;
            reason = "At least " + safeMinutes + " min of effective buffer remains after weather and transfer checks.";
        } else if (effectiveRemaining >= warningMinutes) {
            status = RiskStatus.WARNING;
            reason = "Effective buffer is tight (" + effectiveRemaining + " min remaining after penalties).";
        } else {
            status = RiskStatus.HIGH_RISK;
            reason = "Effective buffer (" + effectiveRemaining + " min) is below the " + warningMinutes + " min safe cutoff.";
        }

        int confidence = computeConfidence(input, freshness);
        int riskScore = computeRiskScore(effectiveRemaining, weather.hazardScore(), freshness, input.sourceType());

        String explanation = buildExplanation(
                input, usable, transfer, reportedDelay, weather.delayMinutes(), stalenessBuffer,
                remaining, effectiveRemaining, reason
        );

        return new RiskResult(
                status,
                usable,
                reportedDelay,
                remaining,
                expectedArrival,
                freshness,
                explanation,
                transfer.effectiveTransferMinutes(),
                weather.delayMinutes(),
                stalenessBuffer,
                effectiveRemaining,
                confidence,
                riskScore,
                factors
        );
    }

    private static TransferBreakdown computeTransferComplexity(RiskInput input, List<RiskFactor> factors) {
        if (!input.multiFactorEnabled()) {
            return new TransferBreakdown(input.transferMinutes(), 0);
        }
        int extra = 0;
        if (input.firstLegType() != null && input.connectingLegType() != null
                && input.firstLegType() != input.connectingLegType()) {
            int intermodal = input.transferMinutes() >= 30 ? 3 : 5;
            extra += intermodal;
            factors.add(new RiskFactor(
                    "Inter-modal transfer",
                    intermodal,
                    "MEDIUM",
                    input.firstLegType() + " → " + input.connectingLegType()
                            + " hub transfer requires station exit & re-boarding (+" + intermodal + " min)."
            ));
        }

        int arrivalHour = input.scheduledArrival().getHour();
        if (arrivalHour >= 23 || arrivalHour < 5) {
            extra += 5;
            factors.add(new RiskFactor(
                    "Late-night transfer",
                    5,
                    "MEDIUM",
                    "Overnight arrival (" + String.format("%02d:%02d", arrivalHour, input.scheduledArrival().getMinute())
                            + ") slows station transfer & feeder access (+5 min)."
            ));
        }

        int boardingCutoff = 3;
        extra += boardingCutoff;
        factors.add(new RiskFactor(
                "Boarding cutoff",
                boardingCutoff,
                "LOW",
                "Minimum 3 min platform/gate boarding cutoff before departure."
        ));

        return new TransferBreakdown(input.transferMinutes() + extra, extra);
    }

    private static WeatherBreakdown computeWeatherHazard(RiskInput input, List<RiskFactor> factors) {
        if (!input.multiFactorEnabled()) {
            return new WeatherBreakdown(0, 0);
        }
        int delay = 0;
        int hazard = 0;

        if (!input.weatherAvailable()) {
            delay += 5;
            hazard += 10;
            factors.add(new RiskFactor(
                    "Weather unavailable",
                    5,
                    "MEDIUM",
                    "Transfer hub visibility feed unavailable; added +5 min uncertainty buffer."
            ));
            return new WeatherBreakdown(delay, hazard);
        }

        Integer vis = input.visibilityMeters();
        if (vis != null) {
            if (vis < 100) {
                int fogPenalty = input.simulation() ? 4 : 15;
                delay += fogPenalty;
                hazard += 18;
                factors.add(new RiskFactor(
                        "Dense fog hazard",
                        fogPenalty,
                        "HIGH",
                        "Visibility " + vis + " m triggers caution-order slowdowns and slower hub walk (+" + fogPenalty + " min)."
                ));
            } else if (vis < 500) {
                int mistPenalty = input.simulation() ? 2 : 8;
                delay += mistPenalty;
                hazard += 10;
                factors.add(new RiskFactor(
                        "Moderate fog",
                        mistPenalty,
                        "MEDIUM",
                        "Visibility " + vis + " m increases signal headway delay (+" + mistPenalty + " min)."
                ));
            } else if (vis < 1000 && !input.simulation()) {
                delay += 3;
                hazard += 5;
                factors.add(new RiskFactor(
                        "Haze / low visibility",
                        3,
                        "LOW",
                        "Visibility " + vis + " m may slow approaches (+3 min)."
                ));
            }
        }

        boolean radiationFogRisk = (vis == null || vis >= 500) && (
                Integer.valueOf(45).equals(input.weatherCode())
                        || Integer.valueOf(48).equals(input.weatherCode())
                        || (input.relativeHumidityPct() != null && input.relativeHumidityPct() >= 90
                        && input.temperatureC() != null && input.temperatureC() <= 12.0)
        );
        if (radiationFogRisk) {
            delay += 4;
            hazard += 6;
            factors.add(new RiskFactor(
                    "Fog formation conditions",
                    4,
                    "MEDIUM",
                    "High humidity & cool air favor fog build-up near transfer hub (+4 min)."
            ));
        }

        if (input.weatherCode() != null && STORM_WEATHER_CODES.contains(input.weatherCode())) {
            delay += 6;
            hazard += 8;
            factors.add(new RiskFactor(
                    "Severe weather alert",
                    6,
                    "HIGH",
                    "Heavy precipitation / storm weather code (" + input.weatherCode() + ") (+6 min)."
            ));
        }

        return new WeatherBreakdown(delay, hazard);
    }

    private static int computeConfidence(RiskInput input, DataFreshness freshness) {
        int score = "LIVE".equalsIgnoreCase(input.sourceType()) ? 95 : 76;
        if (freshness == DataFreshness.AGING) {
            score -= 20;
        } else if (freshness == DataFreshness.STALE) {
            score -= 50;
        } else if (freshness == DataFreshness.MISSING) {
            score -= 65;
        }
        if (input.multiFactorEnabled()) {
            if (!input.weatherAvailable()) {
                score -= 15;
            }
            if (input.visibilityMeters() != null && input.visibilityMeters() < 500) {
                score -= 10;
            }
        }
        return clamp(score, 5, 98);
    }

    private static int computeRiskScore(long effectiveRemaining, int weatherHazard, DataFreshness freshness, String sourceType) {
        int marginScore;
        if (effectiveRemaining >= 45) {
            marginScore = 5;
        } else if (effectiveRemaining >= 30) {
            marginScore = 18;
        } else if (effectiveRemaining >= 10) {
            marginScore = 45;
        } else if (effectiveRemaining >= 0) {
            marginScore = 68;
        } else {
            marginScore = (int) Math.min(82, 72 + Math.abs(effectiveRemaining) / 3);
        }

        int freshnessPenalty = freshness == DataFreshness.AGING ? 10 : 0;
        int sourcePenalty = "LIVE".equalsIgnoreCase(sourceType) ? 0 : 4;
        return clamp(marginScore + weatherHazard + freshnessPenalty + sourcePenalty, 0, 100);
    }

    private static String buildExplanation(
            RiskInput input,
            long usable,
            TransferBreakdown transfer,
            int reportedDelay,
            int weatherDelay,
            int stalenessBuffer,
            long remaining,
            long effectiveRemaining,
            String reason
    ) {
        if (!input.multiFactorEnabled()) {
            return "Scheduled gap minus " + input.transferMinutes() + " min transfer = " + usable
                    + " min usable buffer. Expected delay " + reportedDelay + " min leaves " + remaining + " min. " + reason;
        }
        return "Base buffer " + usable + " min; effective transfer " + transfer.effectiveTransferMinutes()
                + " min, reported delay " + reportedDelay + " min"
                + (weatherDelay > 0 ? ", weather/fog +" + weatherDelay + " min" : "")
                + (stalenessBuffer > 0 ? ", feed-drift +" + stalenessBuffer + " min" : "")
                + " → net effective margin " + effectiveRemaining + " min. " + reason;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private record TransferBreakdown(int effectiveTransferMinutes, int extraMinutes) {
    }

    private record WeatherBreakdown(int delayMinutes, int hazardScore) {
    }
}
