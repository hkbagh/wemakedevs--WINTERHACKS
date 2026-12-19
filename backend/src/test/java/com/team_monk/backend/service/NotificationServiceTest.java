package com.team_monk.backend.service;

import com.team_monk.backend.adapter.persistence.memory.InMemoryNotificationStateRepository;
import com.team_monk.backend.domain.model.DataFreshness;
import com.team_monk.backend.domain.model.Journey;
import com.team_monk.backend.domain.model.Leg;
import com.team_monk.backend.domain.model.NotificationResult;
import com.team_monk.backend.domain.model.NotificationStateRecord;
import com.team_monk.backend.domain.model.RiskStatus;
import com.team_monk.backend.domain.model.TransportType;
import com.team_monk.backend.domain.risk.RiskResult;
import com.team_monk.backend.port.AlertNotifier;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 20, 9, 30, 0, 0, ZoneOffset.ofHoursMinutes(5, 30));
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-20T04:00:00Z"), ZoneOffset.ofHoursMinutes(5, 30));

    private static Journey sampleJourney() {
        return new Journey(
                "J-1001", "Sambalpur", "Delhi", "Jaipur",
                new Leg(TransportType.TRAIN, "12014", NOW.plusMinutes(30)),
                new Leg(TransportType.BUS, "RSRTC-110", NOW.plusMinutes(90)),
                15, false, null, null, RiskStatus.SAFE, NOW.minusHours(1), NOW
        );
    }

    @Test
    void sendsAlertOnceOnRiskEscalationAndSkipsRepeatedIdenticalChecks() {
        InMemoryNotificationStateRepository stateRepo = new InMemoryNotificationStateRepository();
        AtomicInteger calls = new AtomicInteger(0);
        AlertNotifier notifier = new AlertNotifier() {
            @Override
            public String channelName() {
                return "SNS";
            }

            @Override
            public void sendRiskTransition(Journey journey, RiskStatus previousStatus, RiskResult currentRisk) {
                calls.incrementAndGet();
            }
        };

        NotificationService service = new NotificationService(stateRepo, notifier, CLOCK);
        Journey journey = sampleJourney();
        RiskResult highRisk = new RiskResult(RiskStatus.HIGH_RISK, 45, 50, -5L, NOW.plusMinutes(80), DataFreshness.FRESH, "Tight");

        NotificationStateRecord first = service.evaluateAndNotify(journey, RiskStatus.SAFE, highRisk);
        assertThat(first.notificationResult()).isEqualTo(NotificationResult.SENT);
        assertThat(calls.get()).isEqualTo(1);

        NotificationStateRecord second = service.evaluateAndNotify(journey, RiskStatus.HIGH_RISK, highRisk);
        assertThat(second.notificationResult()).isEqualTo(NotificationResult.SKIPPED);
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void recordsFailedStateWithoutThrowingWhenSnsFails() {
        InMemoryNotificationStateRepository stateRepo = new InMemoryNotificationStateRepository();
        AlertNotifier failing = new AlertNotifier() {
            @Override
            public String channelName() {
                return "SNS";
            }

            @Override
            public void sendRiskTransition(Journey journey, RiskStatus previousStatus, RiskResult currentRisk) {
                throw new IllegalStateException("SNS topic unreachable");
            }
        };

        NotificationService service = new NotificationService(stateRepo, failing, CLOCK);
        RiskResult missed = new RiskResult(RiskStatus.MISSED, 45, 75, -30L, NOW.plusMinutes(105), DataFreshness.FRESH, "Missed");

        NotificationStateRecord record = service.evaluateAndNotify(sampleJourney(), RiskStatus.SAFE, missed);

        assertThat(record.notificationResult()).isEqualTo(NotificationResult.FAILED);
        assertThat(record.lastNotifiedRiskStatus()).isEqualTo(RiskStatus.SAFE);
        assertThat(stateRepo.findByJourneyId("J-1001")).isPresent();
    }
}
