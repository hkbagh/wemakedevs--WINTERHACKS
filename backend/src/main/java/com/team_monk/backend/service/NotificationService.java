package com.team_monk.backend.service;

import com.team_monk.backend.domain.model.Journey;
import com.team_monk.backend.domain.model.NotificationResult;
import com.team_monk.backend.domain.model.NotificationStateRecord;
import com.team_monk.backend.domain.model.RiskStatus;
import com.team_monk.backend.domain.risk.RiskResult;
import com.team_monk.backend.port.AlertNotifier;
import com.team_monk.backend.port.NotificationStateRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Evaluates risk transitions and suppresses duplicate alerts when the risk state is unchanged.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationStateRepository stateRepository;
    private final AlertNotifier notifier;
    private final Clock clock;

    public NotificationService(
            NotificationStateRepository stateRepository,
            AlertNotifier notifier,
            Clock clock
    ) {
        this.stateRepository = stateRepository;
        this.notifier = notifier;
        this.clock = clock;
    }

    public NotificationStateRecord evaluateAndNotify(Journey journey, RiskStatus previousStatus, RiskResult currentRisk) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        Optional<NotificationStateRecord> existingOpt = stateRepository.findByJourneyId(journey.journeyId());
        RiskStatus lastNotified = existingOpt.map(NotificationStateRecord::lastNotifiedRiskStatus).orElse(null);
        RiskStatus currentStatus = currentRisk.status();

        if (!shouldNotify(lastNotified, currentStatus)) {
            NotificationStateRecord skipped = new NotificationStateRecord(
                    journey.journeyId(),
                    lastNotified,
                    now,
                    notifier.channelName(),
                    NotificationResult.SKIPPED,
                    "No meaningful risk transition from " + lastNotified + " to " + currentStatus
            );
            return stateRepository.save(skipped);
        }

        try {
            notifier.sendRiskTransition(journey, previousStatus, currentRisk);
            NotificationStateRecord sent = new NotificationStateRecord(
                    journey.journeyId(),
                    currentStatus,
                    now,
                    notifier.channelName(),
                    NotificationResult.SENT,
                    "Notified transition to " + currentStatus
            );
            return stateRepository.save(sent);
        } catch (RuntimeException ex) {
            log.error("Notification delivery failed for journey {} on channel {}: {}",
                    journey.journeyId(), notifier.channelName(), ex.getMessage());
            NotificationStateRecord failed = new NotificationStateRecord(
                    journey.journeyId(),
                    lastNotified != null ? lastNotified : previousStatus,
                    now,
                    notifier.channelName(),
                    NotificationResult.FAILED,
                    ex.getClass().getSimpleName()
            );
            return stateRepository.save(failed);
        }
    }

    private static boolean shouldNotify(RiskStatus lastNotified, RiskStatus currentStatus) {
        if (currentStatus == null || currentStatus == RiskStatus.UNKNOWN) {
            return false;
        }
        if (lastNotified == null) {
            return currentStatus == RiskStatus.WARNING
                    || currentStatus == RiskStatus.HIGH_RISK
                    || currentStatus == RiskStatus.MISSED;
        }
        if (lastNotified == currentStatus) {
            return false;
        }
        // Notify on escalation or recovery back to SAFE after an alert was previously issued.
        return true;
    }
}
