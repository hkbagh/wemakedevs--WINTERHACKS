package com.team_monk.backend.service;

import com.team_monk.backend.domain.model.AlternativeOption;
import com.team_monk.backend.domain.model.Journey;
import com.team_monk.backend.domain.util.TimeUtil;
import com.team_monk.backend.dto.LatePassDtos.AlternativeItemResponse;
import com.team_monk.backend.dto.LatePassDtos.AlternativesResponse;
import com.team_monk.backend.dto.LatePassDtos.RiskResponse;
import com.team_monk.backend.port.AlternativeCatalog;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * Finds and ranks alternative train/bus schedules from the transfer station without claiming unverified seats.
 */
@Service
public class AlternativeService {

    private static final String SAMPLE_SOURCE = "Sample transport schedule dataset";
    private static final String AVAILABILITY_NOTE = "Schedule reference only — live seat availability not confirmed";

    private final JourneyService journeyService;
    private final RiskAssessmentService riskAssessmentService;
    private final AlternativeCatalog catalog;
    private final Clock clock;

    public AlternativeService(
            JourneyService journeyService,
            RiskAssessmentService riskAssessmentService,
            AlternativeCatalog catalog,
            Clock clock
    ) {
        this.journeyService = journeyService;
        this.riskAssessmentService = riskAssessmentService;
        this.catalog = catalog;
        this.clock = clock;
    }

    public AlternativesResponse findAlternatives(String journeyId) {
        Journey journey = journeyService.getEntity(journeyId);
        RiskResponse risk = riskAssessmentService.assessReadOnly(journey);

        OffsetDateTime arrivalBasis = risk.expectedArrival() != null
                ? risk.expectedArrival()
                : journey.firstLeg().scheduledTime();
        OffsetDateTime earliestDeparture = arrivalBasis.plusMinutes(journey.transferTimeMinutes());

        List<AlternativeOption> routeOptions = catalog.findRoute(journey.transferStation(), journey.destination());
        List<AlternativeItemResponse> ranked = routeOptions.stream()
                .map(option -> toAlternativeItem(option, earliestDeparture))
                .sorted(Comparator.comparingLong(AlternativeItemResponse::waitingMinutes))
                .toList();

        return new AlternativesResponse(
                journey.journeyId(),
                journey.transferStation(),
                journey.destination(),
                SAMPLE_SOURCE,
                OffsetDateTime.now(clock),
                journey.simulationEnabled(),
                ranked
        );
    }

    private AlternativeItemResponse toAlternativeItem(AlternativeOption option, OffsetDateTime earliestDeparture) {
        OffsetDateTime dep = TimeUtil.nextOccurrence(option.departure(), earliestDeparture);
        OffsetDateTime arr = TimeUtil.resolveArrival(option.arrival(), dep);
        long waitingMinutes = Math.max(0L, TimeUtil.minutesBetween(earliestDeparture, dep));

        return new AlternativeItemResponse(
                option.id(),
                option.type(),
                option.serviceNumber(),
                option.name(),
                option.fromCity(),
                option.toCity(),
                dep.toString(),
                arr.toString(),
                waitingMinutes,
                AVAILABILITY_NOTE
        );
    }
}
