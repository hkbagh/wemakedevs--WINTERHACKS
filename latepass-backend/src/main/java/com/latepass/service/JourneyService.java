package com.latepass.service;

import com.latepass.dto.Dtos.AlternativesResponse;
import com.latepass.dto.Dtos.CreateJourneyRequest;
import com.latepass.dto.Dtos.LegInput;
import com.latepass.dto.Dtos.RiskResponse;
import com.latepass.exception.ApiException;
import com.latepass.model.Journey;
import com.latepass.model.JourneyUpdate;
import com.latepass.model.Leg;
import com.latepass.model.RiskStatus;
import com.latepass.repository.JourneyRepository;
import com.latepass.util.IdGenerator;
import com.latepass.util.TimeUtil;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class JourneyService {
    private static final int DEFAULT_TRANSFER_MINUTES = 15;

    private final JourneyRepository repo;
    private final RiskAssessmentService assessment;
    private final AlternativeService alternatives;
    private final NotificationService notifications;
    private final Clock clock;

    public JourneyService(JourneyRepository repo, RiskAssessmentService assessment, AlternativeService alternatives,
                          NotificationService notifications, Clock clock) {
        this.repo = repo;
        this.assessment = assessment;
        this.alternatives = alternatives;
        this.notifications = notifications;
        this.clock = clock;
    }

    public Journey create(CreateJourneyRequest req) {
        OffsetDateTime arrival = TimeUtil.parse(req.firstLeg().scheduledTime(), clock.getZone());
        OffsetDateTime departure = TimeUtil.parse(req.connectingLeg().scheduledTime(), clock.getZone());
        if (!departure.isAfter(arrival)) {
            throw ApiException.badRequest("The connecting service must depart after the first service's scheduled arrival.");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        Journey journey = new Journey(IdGenerator.journeyId(),
                req.origin().trim(), req.transferStation().trim(), req.destination().trim(),
                toLeg(req.firstLeg(), arrival), toLeg(req.connectingLeg(), departure),
                req.transferMinutes() != null ? req.transferMinutes() : DEFAULT_TRANSFER_MINUTES,
                RiskStatus.UNKNOWN, null, null, now, now);
        repo.save(journey);
        return journey;
    }

    public Journey get(String journeyId) {
        return repo.findById(journeyId)
                .orElseThrow(() -> ApiException.notFound("Journey " + journeyId + " was not found."));
    }

    /**
     * Calculates risk, appends a history entry when something changed, updates the stored status and fires the
     * alert on a state change. Synchronized so two simultaneous polls cannot both send the same alert
     * (sufficient for a single instance).
     */
    public synchronized RiskResponse evaluateAndRecord(String journeyId) {
        Journey journey = get(journeyId);
        RiskResponse risk = assessment.assess(journey);
        recordUpdate(risk);
        Journey updated = journey.withRisk(risk.status(), risk.evaluatedAt());
        updated = notifications.maybeNotify(updated, risk);
        repo.save(updated);
        return risk;
    }

    public AlternativesResponse alternatives(String journeyId) {
        Journey journey = get(journeyId);
        return alternatives.find(journey, assessment.assess(journey));
    }

    public List<JourneyUpdate> history(String journeyId) {
        get(journeyId);   // 404 for unknown journey
        return repo.findUpdates(journeyId, 50);
    }

    private void recordUpdate(RiskResponse r) {
        JourneyUpdate last = repo.findUpdates(r.journeyId(), 1).stream().findFirst().orElse(null);
        Integer vis = r.weather().visibilityMeters();
        boolean changed = last == null
                || last.riskStatus() != r.status()
                || !Objects.equals(last.delayMinutes(), r.expectedDelayMinutes())
                || last.simulation() != r.simulation()
                || !Objects.equals(last.visibilityMeters(), vis);
        if (!changed) return;
        repo.saveUpdate(new JourneyUpdate(r.journeyId(), r.evaluatedAt(), r.expectedArrival(), r.expectedDelayMinutes(),
                r.remainingBufferMinutes(), vis, r.train().source(), r.weather().source(),
                !r.dataStale() && r.train().available(), r.status(), r.simulation()));
    }

    private static Leg toLeg(LegInput in, OffsetDateTime time) {
        String name = in.serviceName() != null && !in.serviceName().isBlank() ? in.serviceName().trim() : null;
        return new Leg(in.type(), in.serviceNumber().trim(), name, time);
    }
}
