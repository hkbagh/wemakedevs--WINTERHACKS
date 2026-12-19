package com.team_monk.backend.service;

import com.team_monk.backend.adapter.persistence.memory.InMemoryJourneyRepository;
import com.team_monk.backend.adapter.persistence.memory.InMemoryJourneyUpdateRepository;
import com.team_monk.backend.adapter.persistence.memory.InMemoryNotificationStateRepository;
import com.team_monk.backend.adapter.persistence.memory.InMemoryPassRepository;
import com.team_monk.backend.config.AppProperties;
import com.team_monk.backend.domain.model.Journey;
import com.team_monk.backend.domain.model.LatePass;
import com.team_monk.backend.domain.model.Leg;
import com.team_monk.backend.domain.model.RiskStatus;
import com.team_monk.backend.domain.model.TrainStatusSnapshot;
import com.team_monk.backend.domain.model.TransportType;
import com.team_monk.backend.domain.model.VerificationStatus;
import com.team_monk.backend.domain.model.WeatherSnapshot;
import com.team_monk.backend.dto.LatePassDtos.CreatePassRequest;
import com.team_monk.backend.dto.LatePassDtos.PassResponse;
import com.team_monk.backend.dto.LatePassDtos.VerifyPassResponse;
import com.team_monk.backend.port.TrainStatusProvider;
import com.team_monk.backend.port.WeatherProvider;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PassServiceTest {

    private static final ZoneOffset IST = ZoneOffset.ofHoursMinutes(5, 30);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-20T04:00:00Z"), IST);
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);

    private static AppProperties testProperties() {
        return new AppProperties(
                new AppProperties.Storage("memory"),
                new AppProperties.Cors(List.of("http://localhost:5173")),
                new AppProperties.Risk(30, 10, 30),
                new AppProperties.Simulation(45, 75),
                new AppProperties.Weather("https://api.open-meteo.com/v1/forecast", 2000, "Asia/Kolkata"),
                new AppProperties.Railway("", "", 2000),
                new AppProperties.Pass("https://latepass.example.com", "test-signing-secret-value-for-hmac-256", true),
                new AppProperties.RateLimit(60, 1000),
                new AppProperties.Monitor(""),
                new AppProperties.Aws("ap-south-1", null, null)
        );
    }

    @Test
    void createsPassWithUnguessableIdVerifiesItAndDetectsTampering() {
        InMemoryJourneyRepository journeyRepo = new InMemoryJourneyRepository();
        InMemoryJourneyUpdateRepository updateRepo = new InMemoryJourneyUpdateRepository();
        InMemoryNotificationStateRepository stateRepo = new InMemoryNotificationStateRepository();
        InMemoryPassRepository passRepo = new InMemoryPassRepository();
        AppProperties props = testProperties();

        Journey journey = new Journey(
                "J-demo1234", "Sambalpur", "Delhi", "Jaipur",
                new Leg(TransportType.TRAIN, "12014", NOW.plusMinutes(30)),
                new Leg(TransportType.BUS, "RSRTC-110", NOW.plusMinutes(90)),
                15, true, 75, 45, RiskStatus.SAFE, NOW.minusHours(1), NOW
        );
        journeyRepo.save(journey);

        TrainStatusProvider trainProvider = new TrainStatusProvider() {
            @Override
            public TrainStatusSnapshot getStatus(String trainNumber) {
                return new TrainStatusSnapshot(trainNumber, "Train", true, 0, "On time", "Demo", "SAMPLE", false, NOW);
            }

            @Override
            public TrainStatusSnapshot getSimulatedFogStatus(String trainNumber, Integer customDelayMinutes) {
                return new TrainStatusSnapshot(trainNumber, "Train", true, 75, "Fog", "Demo railway dataset", "SIMULATED", true, NOW);
            }
        };
        WeatherProvider weatherProvider = (loc, lat, lon) ->
                new WeatherSnapshot(loc, 28.64, 77.21, true, 800, 12.0, 90, 45, "Forecast", "Open-Meteo", NOW, false);

        NotificationService notificationService = new NotificationService(
                stateRepo,
                new com.team_monk.backend.adapter.notification.LogAlertNotifier(),
                CLOCK
        );
        RiskAssessmentService riskService = new RiskAssessmentService(
                journeyRepo, updateRepo, trainProvider, weatherProvider, notificationService, props, CLOCK
        );
        PassService passService = new PassService(passRepo, journeyRepo, riskService, props, CLOCK);

        PassResponse created = passService.create(new CreatePassRequest("J-demo1234", "Dense fog"));

        assertThat(created.pass().passId()).matches("^LP-[0-9a-f]{16}$");
        assertThat(created.verificationUrl()).isEqualTo("https://latepass.example.com/verify/" + created.pass().passId());
        assertThat(created.pass().simulation()).isTrue();
        assertThat(created.pass().reportedDelayMinutes()).isEqualTo(75);
        assertThat(created.disclaimer()).contains("not an official Indian Railways");

        VerifyPassResponse verified = passService.verify(created.pass().passId());
        assertThat(verified.verificationStatus()).isEqualTo(VerificationStatus.VERIFIED_BY_LATE_PASS);
        assertThat(verified.simulation()).isTrue();

        VerifyPassResponse missing = passService.verify("LP-0000000000000000");
        assertThat(missing.verificationStatus()).isEqualTo(VerificationStatus.INVALID);

        LatePass stored = passRepo.findById(created.pass().passId()).orElseThrow();
        passRepo.save(stored.withReportedDelayMinutes(5));

        VerifyPassResponse tampered = passService.verify(created.pass().passId());
        assertThat(tampered.verificationStatus()).isEqualTo(VerificationStatus.INTEGRITY_CHECK_FAILED);
    }
}
