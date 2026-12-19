package com.team_monk.backend.service;

import com.team_monk.backend.config.AppProperties;
import com.team_monk.backend.domain.model.Journey;
import com.team_monk.backend.dto.LatePassDtos.FogSimulationRequest;
import com.team_monk.backend.dto.LatePassDtos.FogSimulationResponse;
import com.team_monk.backend.dto.LatePassDtos.RiskResponse;
import com.team_monk.backend.port.JourneyRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;

/**
 * Applies controlled fog simulation inputs to a journey and recalculates risk via {@link RiskAssessmentService}.
 */
@Service
public class SimulationService {

    private final JourneyService journeyService;
    private final JourneyRepository journeys;
    private final RiskAssessmentService riskAssessmentService;
    private final AppProperties properties;
    private final Clock clock;

    public SimulationService(
            JourneyService journeyService,
            JourneyRepository journeys,
            RiskAssessmentService riskAssessmentService,
            AppProperties properties,
            Clock clock
    ) {
        this.journeyService = journeyService;
        this.journeys = journeys;
        this.riskAssessmentService = riskAssessmentService;
        this.properties = properties;
        this.clock = clock;
    }

    public FogSimulationResponse setFogSimulation(FogSimulationRequest request) {
        Journey journey = journeyService.getEntity(request.journeyId());
        Integer visibility = request.enabled()
                ? (request.visibilityMeters() != null ? request.visibilityMeters() : properties.simulation().fogVisibilityMeters())
                : null;
        Integer delay = request.enabled()
                ? request.simulatedDelayMinutes()
                : null;

        Journey updated = journey.withSimulation(request.enabled(), delay, visibility, OffsetDateTime.now(clock));
        journeys.save(updated);

        RiskResponse risk = riskAssessmentService.assess(updated);
        return new FogSimulationResponse(
                updated.journeyId(),
                updated.simulationEnabled(),
                visibility,
                risk.expectedDelayMinutes(),
                risk
        );
    }
}
