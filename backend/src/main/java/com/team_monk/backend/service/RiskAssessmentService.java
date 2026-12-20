package com.team_monk.backend.service;

import com.team_monk.backend.config.AppProperties;
import com.team_monk.backend.domain.model.Journey;
import com.team_monk.backend.domain.model.JourneyUpdate;
import com.team_monk.backend.domain.model.NotificationStateRecord;
import com.team_monk.backend.domain.model.RiskStatus;
import com.team_monk.backend.domain.model.TrainStatusSnapshot;
import com.team_monk.backend.domain.model.WeatherSnapshot;
import com.team_monk.backend.domain.risk.RiskEngine;
import com.team_monk.backend.domain.risk.RiskInput;
import com.team_monk.backend.domain.risk.RiskResult;
import com.team_monk.backend.dto.LatePassDtos.RiskFactorResponse;
import com.team_monk.backend.dto.LatePassDtos.RiskResponse;
import com.team_monk.backend.dto.LatePassDtos.TrainStatusResponse;
import com.team_monk.backend.dto.LatePassDtos.WeatherResponse;
import com.team_monk.backend.port.JourneyRepository;
import com.team_monk.backend.port.JourneyUpdateRepository;
import com.team_monk.backend.port.TrainStatusProvider;
import com.team_monk.backend.port.WeatherProvider;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;

/**
 * Orchestrates travel/weather retrieval, deterministic risk evaluation, history recording, and transition alerts.
 */
@Service
public class RiskAssessmentService {

    private final JourneyRepository journeys;
    private final JourneyUpdateRepository updates;
    private final TrainStatusProvider trainStatusProvider;
    private final WeatherProvider weatherProvider;
    private final NotificationService notificationService;
    private final AppProperties properties;
    private final Clock clock;
    private final RiskEngine riskEngine;

    public RiskAssessmentService(
            JourneyRepository journeys,
            JourneyUpdateRepository updates,
            TrainStatusProvider trainStatusProvider,
            WeatherProvider weatherProvider,
            NotificationService notificationService,
            AppProperties properties,
            Clock clock
    ) {
        this.journeys = journeys;
        this.updates = updates;
        this.trainStatusProvider = trainStatusProvider;
        this.weatherProvider = weatherProvider;
        this.notificationService = notificationService;
        this.properties = properties;
        this.clock = clock;
        this.riskEngine = new RiskEngine(
                properties.risk().safeMinutes(),
                properties.risk().warningMinutes(),
                properties.risk().maxStatusAgeMinutes()
        );
    }

    public AssessmentOutcome assessAndRecord(Journey journey) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        TrainStatusSnapshot train = fetchTrain(journey);
        WeatherSnapshot weather = resolveWeather(journey, now);
        RiskResult risk = evaluateRisk(journey, train, weather, now);

        RiskStatus previousStatus = journey.currentRiskStatus();
        Journey updatedJourney = journey.withRiskStatus(risk.status(), now);
        journeys.save(updatedJourney);

        updates.append(new JourneyUpdate(
                journey.journeyId(),
                now,
                risk.expectedArrival(),
                risk.expectedDelayMinutes(),
                weather.visibilityMeters(),
                weather.temperatureC(),
                weather.relativeHumidityPct(),
                weather.source(),
                train.source(),
                risk.dataFreshness(),
                risk.status(),
                risk.remainingBufferMinutes(),
                journey.simulationEnabled() || train.simulated()
        ));

        NotificationStateRecord notification = notificationService.evaluateAndNotify(updatedJourney, previousStatus, risk);

        RiskResponse response = toRiskResponse(updatedJourney, risk, train, weather);
        return new AssessmentOutcome(response, notification);
    }

    public RiskResponse assess(Journey journey) {
        return assessAndRecord(journey).risk();
    }

    /**
     * Evaluates current connection risk without appending history or emitting notifications.
     */
    public RiskResponse assessReadOnly(Journey journey) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        TrainStatusSnapshot train = fetchTrain(journey);
        WeatherSnapshot weather = resolveWeather(journey, now);
        RiskResult risk = evaluateRisk(journey, train, weather, now);
        return toRiskResponse(journey.withRiskStatus(risk.status(), now), risk, train, weather);
    }

    private TrainStatusSnapshot fetchTrain(Journey journey) {
        return journey.simulationEnabled()
                ? trainStatusProvider.getSimulatedFogStatus(journey.firstLeg().serviceNumber(), journey.simulatedDelayMinutes())
                : trainStatusProvider.getStatus(journey.firstLeg().serviceNumber());
    }

    private RiskResult evaluateRisk(Journey journey, TrainStatusSnapshot train, WeatherSnapshot weather, OffsetDateTime now) {
        return riskEngine.evaluate(new RiskInput(
                journey.firstLeg().scheduledTime(),
                journey.connectingLeg().scheduledTime(),
                journey.transferTimeMinutes(),
                train.available() ? train.delayMinutes() : null,
                train.updatedAt(),
                now,
                journey.firstLeg().serviceType(),
                journey.connectingLeg().serviceType(),
                weather != null && weather.available() ? weather.visibilityMeters() : null,
                weather != null && weather.available() ? weather.temperatureC() : null,
                weather != null && weather.available() ? weather.relativeHumidityPct() : null,
                weather != null && weather.available() ? weather.weatherCode() : null,
                weather != null && weather.available(),
                train.sourceType(),
                journey.simulationEnabled() || train.simulated(),
                true
        ));
    }

    private WeatherSnapshot resolveWeather(Journey journey, OffsetDateTime now) {
        WeatherSnapshot base = weatherProvider.getWeather(journey.transferStation(), null, null);
        if (!journey.simulationEnabled()) {
            return base;
        }
        int simulatedVis = journey.simulatedVisibilityMeters() != null
                ? journey.simulatedVisibilityMeters()
                : properties.simulation().fogVisibilityMeters();
        return new WeatherSnapshot(
                base.location(),
                base.latitude(),
                base.longitude(),
                true,
                simulatedVis,
                base.temperatureC(),
                base.relativeHumidityPct(),
                45,
                "Simulated dense fog scenario",
                "Late Pass Fog Simulation",
                now,
                true
        );
    }

    public static RiskResponse toRiskResponse(
            Journey journey,
            RiskResult risk,
            TrainStatusSnapshot train,
            WeatherSnapshot weather
    ) {
        TrainStatusResponse trainDto = new TrainStatusResponse(
                train.serviceNumber(),
                train.serviceName(),
                train.available(),
                train.delayMinutes(),
                train.reason(),
                train.source(),
                train.sourceType(),
                train.simulated(),
                train.updatedAt()
        );
        WeatherResponse weatherDto = new WeatherResponse(
                weather.location(),
                weather.latitude(),
                weather.longitude(),
                weather.available(),
                weather.visibilityMeters(),
                weather.temperatureC(),
                weather.relativeHumidityPct(),
                weather.weatherCode(),
                weather.observationType(),
                weather.source(),
                weather.updatedAt(),
                weather.simulated()
        );
        java.util.List<RiskFactorResponse> factorDtos = risk.factors().stream()
                .map(f -> new RiskFactorResponse(f.name(), f.impactMinutes(), f.severity(), f.detail()))
                .toList();
        return new RiskResponse(
                journey.journeyId(),
                risk.status(),
                risk.usableBufferMinutes(),
                risk.expectedDelayMinutes(),
                risk.remainingBufferMinutes(),
                journey.firstLeg().scheduledTime(),
                risk.expectedArrival(),
                journey.connectingLeg().scheduledTime(),
                journey.transferTimeMinutes(),
                risk.dataFreshness(),
                risk.explanation(),
                train.source(),
                train.updatedAt(),
                journey.simulationEnabled() || train.simulated(),
                trainDto,
                weatherDto,
                risk.effectiveTransferMinutes(),
                risk.weatherDelayMinutes(),
                risk.stalenessBufferMinutes(),
                risk.effectiveRemainingBufferMinutes(),
                risk.confidencePercent(),
                risk.riskScore(),
                factorDtos
        );
    }

    public record AssessmentOutcome(RiskResponse risk, NotificationStateRecord notification) {
    }
}
