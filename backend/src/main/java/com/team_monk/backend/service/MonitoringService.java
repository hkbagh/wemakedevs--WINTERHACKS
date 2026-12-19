package com.team_monk.backend.service;

import com.team_monk.backend.domain.model.Journey;
import com.team_monk.backend.domain.model.NotificationResult;
import com.team_monk.backend.dto.LatePassDtos.MonitorRunResponse;
import com.team_monk.backend.port.JourneyRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Re-evaluates all stored journeys during scheduled monitoring cycles (triggered by EventBridge/Lambda or admin check).
 */
@Service
public class MonitoringService {

    private final JourneyRepository journeys;
    private final RiskAssessmentService riskAssessment;
    private final Clock clock;

    public MonitoringService(
            JourneyRepository journeys,
            RiskAssessmentService riskAssessment,
            Clock clock
    ) {
        this.journeys = journeys;
        this.riskAssessment = riskAssessment;
        this.clock = clock;
    }

    public MonitorRunResponse runScheduledChecks() {
        List<Journey> all = journeys.findAll();
        int sent = 0;
        int skipped = 0;
        int failed = 0;

        for (Journey journey : all) {
            RiskAssessmentService.AssessmentOutcome outcome = riskAssessment.assessAndRecord(journey);
            NotificationResult result = outcome.notification().notificationResult();
            if (result == NotificationResult.SENT) {
                sent++;
            } else if (result == NotificationResult.FAILED) {
                failed++;
            } else {
                skipped++;
            }
        }

        return new MonitorRunResponse(all.size(), sent, skipped, failed, OffsetDateTime.now(clock));
    }
}
