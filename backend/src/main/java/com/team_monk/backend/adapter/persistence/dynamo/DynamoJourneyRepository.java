package com.team_monk.backend.adapter.persistence.dynamo;

import com.team_monk.backend.config.AppProperties;
import com.team_monk.backend.domain.model.Journey;
import com.team_monk.backend.domain.model.Leg;
import com.team_monk.backend.domain.model.RiskStatus;
import com.team_monk.backend.domain.model.TransportType;
import com.team_monk.backend.port.JourneyRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.team_monk.backend.adapter.persistence.dynamo.DynamoAttributeSupport.*;

@Repository
@ConditionalOnProperty(name = "app.storage.mode", havingValue = "dynamodb")
public class DynamoJourneyRepository implements JourneyRepository {

    private final DynamoDbClient client;
    private final String tableName;

    public DynamoJourneyRepository(DynamoDbClient client, AppProperties properties) {
        this.client = client;
        this.tableName = properties.aws().dynamodb().journeysTable();
    }

    @Override
    public Journey save(Journey journey) {
        client.putItem(PutItemRequest.builder()
                .tableName(tableName)
                .item(toItem(journey))
                .build());
        return journey;
    }

    @Override
    public Optional<Journey> findById(String journeyId) {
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
    public List<Journey> findAll() {
        List<Journey> result = new ArrayList<>();
        Map<String, AttributeValue> lastKey = null;
        do {
            ScanRequest.Builder builder = ScanRequest.builder().tableName(tableName);
            if (lastKey != null && !lastKey.isEmpty()) {
                builder.exclusiveStartKey(lastKey);
            }
            ScanResponse response = client.scan(builder.build());
            for (Map<String, AttributeValue> item : response.items()) {
                result.add(fromItem(item));
            }
            lastKey = response.hasLastEvaluatedKey() ? response.lastEvaluatedKey() : null;
        } while (lastKey != null && !lastKey.isEmpty());
        return result;
    }

    static Map<String, AttributeValue> toItem(Journey j) {
        Map<String, AttributeValue> item = new LinkedHashMap<>();
        putString(item, "journeyId", j.journeyId());
        putString(item, "origin", j.origin());
        putString(item, "transferStation", j.transferStation());
        putString(item, "destination", j.destination());
        putString(item, "firstLegType", j.firstLeg().serviceType().name());
        putString(item, "firstLegNumber", j.firstLeg().serviceNumber());
        putDateTime(item, "firstLegTime", j.firstLeg().scheduledTime());
        putString(item, "connectingLegType", j.connectingLeg().serviceType().name());
        putString(item, "connectingLegNumber", j.connectingLeg().serviceNumber());
        putDateTime(item, "connectingLegTime", j.connectingLeg().scheduledTime());
        putNumber(item, "transferTimeMinutes", j.transferTimeMinutes());
        putBool(item, "simulationEnabled", j.simulationEnabled());
        putNumber(item, "simulatedDelayMinutes", j.simulatedDelayMinutes());
        putNumber(item, "simulatedVisibilityMeters", j.simulatedVisibilityMeters());
        putString(item, "currentRiskStatus", j.currentRiskStatus().name());
        putDateTime(item, "createdAt", j.createdAt());
        putDateTime(item, "updatedAt", j.updatedAt());
        return item;
    }

    static Journey fromItem(Map<String, AttributeValue> item) {
        return new Journey(
                str(item, "journeyId"),
                str(item, "origin"),
                str(item, "transferStation"),
                str(item, "destination"),
                new Leg(
                        TransportType.valueOf(str(item, "firstLegType")),
                        str(item, "firstLegNumber"),
                        dateTime(item, "firstLegTime")
                ),
                new Leg(
                        TransportType.valueOf(str(item, "connectingLegType")),
                        str(item, "connectingLegNumber"),
                        dateTime(item, "connectingLegTime")
                ),
                Optional.ofNullable(intVal(item, "transferTimeMinutes")).orElse(0),
                boolVal(item, "simulationEnabled"),
                intVal(item, "simulatedDelayMinutes"),
                intVal(item, "simulatedVisibilityMeters"),
                RiskStatus.valueOf(Optional.ofNullable(str(item, "currentRiskStatus")).orElse("UNKNOWN")),
                dateTime(item, "createdAt"),
                dateTime(item, "updatedAt")
        );
    }
}
