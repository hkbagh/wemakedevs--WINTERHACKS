package com.team_monk.backend.adapter.persistence.dynamo;

import com.team_monk.backend.config.AppProperties;
import com.team_monk.backend.domain.model.DataFreshness;
import com.team_monk.backend.domain.model.Journey;
import com.team_monk.backend.domain.model.JourneyUpdate;
import com.team_monk.backend.domain.model.LatePass;
import com.team_monk.backend.domain.model.Leg;
import com.team_monk.backend.domain.model.NotificationResult;
import com.team_monk.backend.domain.model.NotificationStateRecord;
import com.team_monk.backend.domain.model.RiskStatus;
import com.team_monk.backend.domain.model.TransportType;
import com.team_monk.backend.dto.ComponentHealth;
import com.team_monk.backend.dto.HealthStatus;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.DescribeTableRequest;
import software.amazon.awssdk.services.dynamodb.model.DescribeTableResponse;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.PutItemResponse;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryResponse;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DynamoRepositoriesTest {

    private static final OffsetDateTime TS = OffsetDateTime.of(2026, 12, 20, 10, 0, 0, 0, ZoneOffset.ofHoursMinutes(5, 30));

    private static AppProperties props() {
        return new AppProperties(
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
                        new AppProperties.Aws.DynamoDb("", false, "JourneysTbl", "UpdatesTbl", "PassesTbl", "NotifyTbl"),
                        new AppProperties.Aws.Sns(true, "arn:aws:sns:ap-south-1:123456789012:alerts", "")
                )
        );
    }

    @Test
    void savesAndReadsJourneyWithAllFields() {
        DynamoDbClient client = mock(DynamoDbClient.class);
        when(client.putItem(any(PutItemRequest.class))).thenReturn(PutItemResponse.builder().build());

        DynamoJourneyRepository repo = new DynamoJourneyRepository(client, props());
        Journey input = new Journey(
                "J-aws1234", "Sambalpur", "Delhi", "Jaipur",
                new Leg(TransportType.TRAIN, "12014", TS),
                new Leg(TransportType.BUS, "RSRTC-110", TS.plusHours(1)),
                15, true, 75, 45, RiskStatus.HIGH_RISK, TS.minusHours(1), TS
        );

        repo.save(input);
        Map<String, AttributeValue> item = DynamoJourneyRepository.toItem(input);
        when(client.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder().item(item).build());

        Optional<Journey> loaded = repo.findById("J-aws1234");
        assertThat(loaded).contains(input);
    }

    @Test
    void savesAndQueriesJourneyUpdatesNewestFirst() {
        DynamoDbClient client = mock(DynamoDbClient.class);
        when(client.putItem(any(PutItemRequest.class))).thenReturn(PutItemResponse.builder().build());

        DynamoJourneyUpdateRepository repo = new DynamoJourneyUpdateRepository(client, props());
        JourneyUpdate update = new JourneyUpdate(
                "J-aws1234", TS, TS.plusMinutes(75), 75, 45, 11.5, 92,
                "Open-Meteo", "Demo", DataFreshness.FRESH, RiskStatus.MISSED, -30L, true
        );

        repo.append(update);
        when(client.query(any(QueryRequest.class))).thenReturn(
                QueryResponse.builder().items(DynamoJourneyUpdateRepository.toItem(update)).build()
        );

        List<JourneyUpdate> history = repo.findByJourneyId("J-aws1234");
        assertThat(history).containsExactly(update);
        verify(client).query(any(QueryRequest.class));
    }

    @Test
    void savesAndReadsLatePassAndNotificationState() {
        DynamoDbClient client = mock(DynamoDbClient.class);
        when(client.putItem(any(PutItemRequest.class))).thenReturn(PutItemResponse.builder().build());

        DynamoPassRepository passRepo = new DynamoPassRepository(client, props());
        LatePass pass = new LatePass(
                "LP-0123456789abcdef", "J-aws1234", "Sambalpur", "Delhi", "Jaipur", "12014", "Delhi",
                75, "Fog", "Demo", "SIMULATED", TS, TS.plusMinutes(1), true, RiskStatus.MISSED, "hmac-hash"
        );
        passRepo.save(pass);
        when(client.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().item(DynamoPassRepository.toItem(pass)).build());

        assertThat(passRepo.findById("LP-0123456789abcdef")).contains(pass);

        DynamoNotificationStateRepository stateRepo = new DynamoNotificationStateRepository(client, props());
        NotificationStateRecord state = new NotificationStateRecord(
                "J-aws1234", RiskStatus.MISSED, TS, "SNS", NotificationResult.SENT, "Notified"
        );
        stateRepo.save(state);
        when(client.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().item(DynamoNotificationStateRepository.toItem(state)).build());

        assertThat(stateRepo.findByJourneyId("J-aws1234")).contains(state);
    }

    @Test
    void dynamoHealthIndicatorReportsUpAndDownCorrectly() {
        DynamoDbClient client = mock(DynamoDbClient.class);
        DynamoDbHealthIndicator indicator = new DynamoDbHealthIndicator(client, props());

        when(client.describeTable(any(DescribeTableRequest.class)))
                .thenReturn(DescribeTableResponse.builder().build());
        ComponentHealth up = indicator.check();
        assertThat(up.status()).isEqualTo(HealthStatus.UP);

        when(client.describeTable(any(DescribeTableRequest.class)))
                .thenThrow(new IllegalStateException("Connection refused"));
        ComponentHealth down = indicator.check();
        assertThat(down.status()).isEqualTo(HealthStatus.DOWN);
        assertThat(down.details()).containsEntry("error", "IllegalStateException");
    }
}
