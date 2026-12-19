package com.team_monk.backend.adapter.persistence.dynamo;

import com.team_monk.backend.config.AppProperties;
import com.team_monk.backend.domain.model.NotificationResult;
import com.team_monk.backend.domain.model.NotificationStateRecord;
import com.team_monk.backend.domain.model.RiskStatus;
import com.team_monk.backend.port.NotificationStateRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static com.team_monk.backend.adapter.persistence.dynamo.DynamoAttributeSupport.*;

@Repository
@ConditionalOnProperty(name = "app.storage.mode", havingValue = "dynamodb")
public class DynamoNotificationStateRepository implements NotificationStateRepository {

    private final DynamoDbClient client;
    private final String tableName;

    public DynamoNotificationStateRepository(DynamoDbClient client, AppProperties properties) {
        this.client = client;
        this.tableName = properties.aws().dynamodb().notificationStateTable();
    }

    @Override
    public Optional<NotificationStateRecord> findByJourneyId(String journeyId) {
        GetItemResponse response = client.getItem(GetItemRequest.builder()
                .tableName(tableName)
                .key(Map.of("journeyId", AttributeValue.fromS(journeyId)))
                .build());
        if (!response.hasItem() || response.item().isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(fromItem(response.item()));
    }

    @Override
    public NotificationStateRecord save(NotificationStateRecord state) {
        client.putItem(PutItemRequest.builder()
                .tableName(tableName)
                .item(toItem(state))
                .build());
        return state;
    }

    static Map<String, AttributeValue> toItem(NotificationStateRecord s) {
        Map<String, AttributeValue> item = new LinkedHashMap<>();
        putString(item, "journeyId", s.journeyId());
        if (s.lastNotifiedRiskStatus() != null) {
            putString(item, "lastNotifiedRiskStatus", s.lastNotifiedRiskStatus().name());
        }
        putDateTime(item, "lastNotificationTime", s.lastNotificationTime());
        putString(item, "notificationChannel", s.notificationChannel());
        putString(item, "notificationResult", s.notificationResult().name());
        putString(item, "detail", s.detail());
        return item;
    }

    static NotificationStateRecord fromItem(Map<String, AttributeValue> item) {
        String statusStr = str(item, "lastNotifiedRiskStatus");
        return new NotificationStateRecord(
                str(item, "journeyId"),
                statusStr != null ? RiskStatus.valueOf(statusStr) : null,
                dateTime(item, "lastNotificationTime"),
                str(item, "notificationChannel"),
                NotificationResult.valueOf(str(item, "notificationResult")),
                str(item, "detail")
        );
    }
}
