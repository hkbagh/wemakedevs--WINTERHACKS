package com.team_monk.backend.adapter.persistence.dynamo;

import com.team_monk.backend.config.AppProperties;
import com.team_monk.backend.domain.model.LatePass;
import com.team_monk.backend.domain.model.RiskStatus;
import com.team_monk.backend.port.PassRepository;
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
public class DynamoPassRepository implements PassRepository {

    private final DynamoDbClient client;
    private final String tableName;

    public DynamoPassRepository(DynamoDbClient client, AppProperties properties) {
        this.client = client;
        this.tableName = properties.aws().dynamodb().passesTable();
    }

    @Override
    public LatePass save(LatePass pass) {
        client.putItem(PutItemRequest.builder()
                .tableName(tableName)
                .item(toItem(pass))
                .build());
        return pass;
    }

    @Override
    public Optional<LatePass> findById(String passId) {
        GetItemResponse response = client.getItem(GetItemRequest.builder()
                .tableName(tableName)
                .key(Map.of("passId", AttributeValue.fromS(passId)))
                .build());
        if (!response.hasItem() || response.item().isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(fromItem(response.item()));
    }

    static Map<String, AttributeValue> toItem(LatePass p) {
        Map<String, AttributeValue> item = new LinkedHashMap<>();
        putString(item, "passId", p.passId());
        putString(item, "journeyId", p.journeyId());
        putString(item, "origin", p.origin());
        putString(item, "transferStation", p.transferStation());
        putString(item, "destination", p.destination());
        putString(item, "serviceNumber", p.serviceNumber());
        putString(item, "station", p.station());
        putNumber(item, "reportedDelayMinutes", p.reportedDelayMinutes());
        putString(item, "reportedReason", p.reportedReason());
        putString(item, "source", p.source());
        putString(item, "sourceType", p.sourceType());
        putDateTime(item, "sourceUpdatedAt", p.sourceUpdatedAt());
        putDateTime(item, "generatedAt", p.generatedAt());
        putBool(item, "simulation", p.simulation());
        putString(item, "riskStatus", p.riskStatus().name());
        putString(item, "integrityHash", p.integrityHash());
        return item;
    }

    static LatePass fromItem(Map<String, AttributeValue> item) {
        return new LatePass(
                str(item, "passId"),
                str(item, "journeyId"),
                str(item, "origin"),
                str(item, "transferStation"),
                str(item, "destination"),
                str(item, "serviceNumber"),
                str(item, "station"),
                Optional.ofNullable(intVal(item, "reportedDelayMinutes")).orElse(0),
                str(item, "reportedReason"),
                str(item, "source"),
                str(item, "sourceType"),
                dateTime(item, "sourceUpdatedAt"),
                dateTime(item, "generatedAt"),
                boolVal(item, "simulation"),
                RiskStatus.valueOf(str(item, "riskStatus")),
                str(item, "integrityHash")
        );
    }
}
