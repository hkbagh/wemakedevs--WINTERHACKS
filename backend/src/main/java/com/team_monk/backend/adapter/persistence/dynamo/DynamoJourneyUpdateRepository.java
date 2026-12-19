package com.team_monk.backend.adapter.persistence.dynamo;

import com.team_monk.backend.config.AppProperties;
import com.team_monk.backend.domain.model.DataFreshness;
import com.team_monk.backend.domain.model.JourneyUpdate;
import com.team_monk.backend.domain.model.RiskStatus;
import com.team_monk.backend.port.JourneyUpdateRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryResponse;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.team_monk.backend.adapter.persistence.dynamo.DynamoAttributeSupport.*;

@Repository
@ConditionalOnProperty(name = "app.storage.mode", havingValue = "dynamodb")
public class DynamoJourneyUpdateRepository implements JourneyUpdateRepository {

    private final DynamoDbClient client;
    private final String tableName;

    public DynamoJourneyUpdateRepository(DynamoDbClient client, AppProperties properties) {
        this.client = client;
        this.tableName = properties.aws().dynamodb().journeyUpdatesTable();
    }

    @Override
    public JourneyUpdate append(JourneyUpdate update) {
        client.putItem(PutItemRequest.builder()
                .tableName(tableName)
                .item(toItem(update))
                .build());
        return update;
    }

    @Override
    public List<JourneyUpdate> findByJourneyId(String journeyId) {
        QueryResponse response = client.query(QueryRequest.builder()
                .tableName(tableName)
                .keyConditionExpression("journeyId = :jid")
                .expressionAttributeValues(Map.of(":jid", AttributeValue.fromS(journeyId)))
                .scanIndexForward(false)
                .limit(50)
                .build());
        return response.items().stream().map(DynamoJourneyUpdateRepository::fromItem).toList();
    }

    static Map<String, AttributeValue> toItem(JourneyUpdate u) {
        Map<String, AttributeValue> item = new LinkedHashMap<>();
        putString(item, "journeyId", u.journeyId());
        putDateTime(item, "updateTimestamp", u.updateTimestamp());
        putDateTime(item, "expectedArrival", u.expectedArrival());
        putNumber(item, "reportedDelayMinutes", u.reportedDelayMinutes());
        putNumber(item, "visibilityMeters", u.visibilityMeters());
        putNumber(item, "temperatureC", u.temperatureC());
        putNumber(item, "humidityPct", u.humidityPct());
        putString(item, "weatherSource", u.weatherSource());
        putString(item, "source", u.source());
        putString(item, "dataFreshness", u.dataFreshness().name());
        putString(item, "riskStatus", u.riskStatus().name());
        putNumber(item, "remainingBufferMinutes", u.remainingBufferMinutes());
        putBool(item, "simulation", u.simulation());
        return item;
    }

    static JourneyUpdate fromItem(Map<String, AttributeValue> item) {
        return new JourneyUpdate(
                str(item, "journeyId"),
                dateTime(item, "updateTimestamp"),
                dateTime(item, "expectedArrival"),
                intVal(item, "reportedDelayMinutes"),
                intVal(item, "visibilityMeters"),
                doubleVal(item, "temperatureC"),
                intVal(item, "humidityPct"),
                str(item, "weatherSource"),
                str(item, "source"),
                DataFreshness.valueOf(str(item, "dataFreshness")),
                RiskStatus.valueOf(str(item, "riskStatus")),
                longVal(item, "remainingBufferMinutes"),
                boolVal(item, "simulation")
        );
    }
}
