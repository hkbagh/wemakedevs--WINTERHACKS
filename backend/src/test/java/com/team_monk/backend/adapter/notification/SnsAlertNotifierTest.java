package com.team_monk.backend.adapter.notification;

import com.team_monk.backend.config.AppProperties;
import com.team_monk.backend.domain.model.DataFreshness;
import com.team_monk.backend.domain.model.Journey;
import com.team_monk.backend.domain.model.Leg;
import com.team_monk.backend.domain.model.RiskStatus;
import com.team_monk.backend.domain.model.TransportType;
import com.team_monk.backend.domain.risk.RiskResult;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.PublishRequest;
import software.amazon.awssdk.services.sns.model.PublishResponse;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SnsAlertNotifierTest {

    private static final OffsetDateTime TS = OffsetDateTime.of(2026, 12, 20, 10, 0, 0, 0, ZoneOffset.ofHoursMinutes(5, 30));

    @Test
    void publishesFormattedRiskTransitionMessageToConfiguredSnsTopic() {
        SnsClient snsClient = mock(SnsClient.class);
        when(snsClient.publish(any(PublishRequest.class)))
                .thenReturn(PublishResponse.builder().messageId("msg-1").build());

        AppProperties props = new AppProperties(
                new AppProperties.Storage("dynamodb"),
                new AppProperties.Cors(List.of()),
                new AppProperties.Risk(30, 10, 30),
                new AppProperties.Simulation(45, 75),
                new AppProperties.Weather("https://api.open-meteo.com/v1/forecast", 2000, "Asia/Kolkata"),
                new AppProperties.Railway("", "", 2000),
                new AppProperties.Pass("http://localhost:5173", "secret", true),
                new AppProperties.RateLimit(60, 1000),
                new AppProperties.Monitor("secret"),
                new AppProperties.Aws(
                        "ap-south-1",
                        null,
                        new AppProperties.Aws.Sns(true, "arn:aws:sns:ap-south-1:123456789012:latepass-alerts", "")
                )
        );

        SnsAlertNotifier notifier = new SnsAlertNotifier(snsClient, props);
        Journey journey = new Journey(
                "J-sns1", "Sambalpur", "Delhi", "Jaipur",
                new Leg(TransportType.TRAIN, "12014", TS),
                new Leg(TransportType.BUS, "RSRTC-110", TS.plusHours(1)),
                15, true, 75, 45, RiskStatus.HIGH_RISK, TS.minusHours(1), TS
        );
        RiskResult risk = new RiskResult(RiskStatus.HIGH_RISK, 45, 50, -5L, TS.plusMinutes(50), DataFreshness.FRESH, "Tight transfer");

        notifier.sendRiskTransition(journey, RiskStatus.SAFE, risk);

        ArgumentCaptor<PublishRequest> captor = ArgumentCaptor.forClass(PublishRequest.class);
        verify(snsClient).publish(captor.capture());
        PublishRequest sent = captor.getValue();

        assertThat(sent.topicArn()).isEqualTo("arn:aws:sns:ap-south-1:123456789012:latepass-alerts");
        assertThat(sent.subject()).contains("Late Pass Alert").contains("HIGH_RISK");
        assertThat(sent.message()).contains("Sambalpur -> Delhi -> Jaipur").contains("SIMULATION");
    }
}
