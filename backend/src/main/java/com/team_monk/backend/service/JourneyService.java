package com.team_monk.backend.service;

import com.team_monk.backend.domain.model.Journey;
import com.team_monk.backend.domain.model.JourneyUpdate;
import com.team_monk.backend.domain.model.Leg;
import com.team_monk.backend.domain.model.RiskStatus;
import com.team_monk.backend.domain.util.IdGenerator;
import com.team_monk.backend.domain.util.TimeUtil;
import com.team_monk.backend.dto.LatePassDtos.CreateJourneyRequest;
import com.team_monk.backend.dto.LatePassDtos.JourneyHistoryItem;
import com.team_monk.backend.dto.LatePassDtos.JourneyHistoryResponse;
import com.team_monk.backend.dto.LatePassDtos.JourneyResponse;
import com.team_monk.backend.dto.LatePassDtos.LegResponse;
import com.team_monk.backend.exception.ApiException;
import com.team_monk.backend.port.JourneyRepository;
import com.team_monk.backend.port.JourneyUpdateRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Manages journey lifecycle and status update history.
 */
@Service
public class JourneyService {

    private final JourneyRepository journeys;
    private final JourneyUpdateRepository updates;
    private final Clock clock;

    public JourneyService(JourneyRepository journeys, JourneyUpdateRepository updates, Clock clock) {
        this.journeys = journeys;
        this.updates = updates;
        this.clock = clock;
    }

    public JourneyResponse create(CreateJourneyRequest request) {
        OffsetDateTime arrival = TimeUtil.parseIsoOrLocalDateTime(request.firstLeg().scheduledArrival(), TimeUtil.IST);
        OffsetDateTime departure = TimeUtil.parseIsoOrLocalDateTime(request.connectingLeg().scheduledDeparture(), TimeUtil.IST);
        if (!departure.isAfter(arrival)) {
            throw ApiException.badRequest("Connecting departure must be after first leg scheduled arrival");
        }

        OffsetDateTime now = OffsetDateTime.now(clock);
        String connectingNumber = request.connectingLeg().serviceNumber() == null || request.connectingLeg().serviceNumber().isBlank()
                ? "CONNECTING"
                : request.connectingLeg().serviceNumber().trim();

        Journey journey = new Journey(
                IdGenerator.journeyId(),
                request.origin().trim(),
                request.transferStation().trim(),
                request.destination().trim(),
                new Leg(request.firstLeg().serviceType(), request.firstLeg().serviceNumber().trim(), arrival),
                new Leg(request.connectingLeg().serviceType(), connectingNumber, departure),
                request.transferTimeMinutes(),
                false,
                null,
                null,
                RiskStatus.UNKNOWN,
                now,
                now
        );

        journeys.save(journey);
        return toResponse(journey);
    }

    public Journey getEntity(String journeyId) {
        return journeys.findById(journeyId)
                .orElseThrow(() -> ApiException.notFound("Journey not found: " + journeyId));
    }

    public JourneyResponse get(String journeyId) {
        return toResponse(getEntity(journeyId));
    }

    public JourneyHistoryResponse history(String journeyId) {
        getEntity(journeyId);
        List<JourneyUpdate> list = updates.findByJourneyId(journeyId);
        List<JourneyHistoryItem> items = list.stream()
                .map(u -> new JourneyHistoryItem(
                        u.updateTimestamp(),
                        u.expectedArrival(),
                        u.reportedDelayMinutes(),
                        u.visibilityMeters(),
                        u.source(),
                        u.dataFreshness(),
                        u.riskStatus(),
                        u.remainingBufferMinutes(),
                        u.simulation()
                ))
                .toList();
        return new JourneyHistoryResponse(journeyId, items);
    }

    public static JourneyResponse toResponse(Journey journey) {
        return new JourneyResponse(
                journey.journeyId(),
                journey.origin(),
                journey.transferStation(),
                journey.destination(),
                new LegResponse(
                        journey.firstLeg().serviceType(),
                        journey.firstLeg().serviceNumber(),
                        journey.firstLeg().scheduledTime()
                ),
                new LegResponse(
                        journey.connectingLeg().serviceType(),
                        journey.connectingLeg().serviceNumber(),
                        journey.connectingLeg().scheduledTime()
                ),
                journey.transferTimeMinutes(),
                journey.simulationEnabled(),
                journey.currentRiskStatus(),
                journey.createdAt(),
                journey.updatedAt()
        );
    }
}
