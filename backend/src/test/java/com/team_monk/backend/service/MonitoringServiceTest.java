package com.team_monk.backend.service;

import com.team_monk.backend.adapter.persistence.memory.InMemoryJourneyRepository;
import com.team_monk.backend.adapter.persistence.memory.InMemoryJourneyUpdateRepository;
import com.team_monk.backend.adapter.persistence.memory.InMemoryNotificationStateRepository;
import com.team_monk.backend.config.AppProperties;
import com.team_monk.backend.domain.model.Journey;
import com.team_monk.backend.domain.model.Leg;
import com.team_monk.backend.domain.model.RiskStatus;
import com.team_monk.backend.domain.model.TrainStatusSnapshot;
import com.team_monk.backend.domain.model.TransportType;
import com.team_monk.backend.domain.model.WeatherSnapshot;
import com.team_monk.backend.domain.risk.RiskResult;
import com.team_monk.backend.dto.LatePassDtos.MonitorRunResponse;
import com.team_monk.backend.port.AlertNotifier;
import com.team_monk.backend.port.TrainStatusProvider;
import com.team_monk.backend.port.WeatherProvider;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class MonitoringServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-20T04:00:00Z"), ZoneOffset.ofHoursMinutes(5, 30));
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);

    @Test
    void evaluatesAllJourneysAndCountsSentAndSkippedTransitions() {
        InMemoryJourneyRepository journeyRepo = new InMemoryJourneyRepository();
        InMemoryJourneyUpdateRepository updateRepo = new InMemoryJourneyUpdateRepository();
        InMemoryNotificationStateRepository stateRepo = new InMemoryNotificationStateRepository();
        AppProperties props = new AppProperties(
                new AppProperties.Storage("memory"),
                new AppProperties.Cors(List.of()),
                new AppProperties.Risk(30, 10, 30),
                new AppProperties.Simulation(45, 75),
                new AppProperties.Weather("https://api.open-meteo.com/v1/forecast", 2000, "Asia/Kolkata"),
                new AppProperties.Railway("", "", 2000),
                new AppProperties.Pass("http://localhost:5173", "secret", false),
                new AppProperties.RateLimit(60, 1000),
                new AppProperties.Monitor(""),
                new AppProperties.Aws("ap-south-1", null, null)
        );

        journeyRepo.save(new Journey(
                "J-mon1", "Sambalpur", "Delhi", "Jaipur",
                new Leg(TransportType.TRAIN, "12014", NOW.plusMinutes(30)),
                new Leg(TransportType.BUS, "RSRTC-110", NOW.plusMinutes(90)),
                15, false, null, null, RiskStatus.SAFE, NOW.minusHours(1), NOW
        ));

        TrainStatusProvider delayedTrains = new TrainStatusProvider() {
            @Override
            public TrainStatusSnapshot getStatus(String trainNumber) {
                return new TrainStatusSnapshot(trainNumber, "Train", true, 50, "Fog", "Demo", "SAMPLE", false, NOW);
            }

            @Override
            public TrainStatusSnapshot getSimulatedFogStatus(String trainNumber, Integer customDelayMinutes) {
                return getStatus(trainNumber);
            }
        };
        WeatherProvider weather = (loc, lat, lon) ->
                new WeatherSnapshot(loc, 28.64, 77.21, true, 100, 9.0, 95, 45, "Forecast", "Open-Meteo", NOW, false);

        AtomicInteger snsCalls = new AtomicInteger();
        AlertNotifier notifier = new AlertNotifier() {
            @Override
            public String channelName() {
                return "SNS";
            }

            @Override
            public void sendRiskTransition(Journey journey, RiskStatus previousStatus, RiskResult currentRisk) {
                snsCalls.incrementAndGet();
            }
        };

        NotificationService notificationService = new NotificationService(stateRepo, notifier, CLOCK);
        RiskAssessmentService riskService = new RiskAssessmentService(
                journeyRepo, updateRepo, delayedTrains, weather, notificationService, props, CLOCK
        );
        MonitoringService monitor = new MonitoringService(journeyRepo, riskService, CLOCK);

        MonitorRunResponse firstRun = monitor.runScheduledChecks();
        assertThat(firstRun.journeysEvaluated()).isEqualTo(1);
        assertThat(firstRun.alertsSent()).isEqualTo(1);
        assertThat(firstRun.alertsSkipped()).isEqualTo(0);
        assertThat(snsCalls.get()).isEqualTo(1);

        MonitorRunResponse secondRun = monitor.runScheduledChecks();
        assertThat(secondRun.journeysEvaluated()).isEqualTo(1);
        assertThat(secondRun.alertsSent()).isEqualTo(0);
        assertThat(secondRun.alertsSkipped()).isEqualTo(1);
        assertThat(snsCalls.get()).isEqualTo(1);
        assertThat(updateRepo.findByJourneyId("J-mon1")).hasSize(2);
    }
}
