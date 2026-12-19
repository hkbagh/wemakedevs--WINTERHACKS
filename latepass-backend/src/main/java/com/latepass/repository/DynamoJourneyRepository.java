package com.latepass.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.latepass.config.AppProperties;
import com.latepass.model.Journey;
import com.latepass.model.JourneyUpdate;
import com.latepass.util.TimeUtil;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Stores each record as a JSON document in a "data" attribute, keyed by the real DynamoDB keys
 * (Journeys: journeyId; JourneyUpdates: journeyId + updateTimestamp). Keeps the code small and avoids
 * bean-mapping surprises; promote fields to top-level attributes later if you need to query on them.
 */
@Repository
@ConditionalOnProperty(name = "latepass.storage", havingValue = "dynamodb")
public class DynamoJourneyRepository implements JourneyRepository {
    private final DynamoDbClient db;
    private final ObjectMapper mapper;
    private final String journeysTable;
    private final String updatesTable;

    public DynamoJourneyRepository(DynamoDbClient db, ObjectMapper mapper, AppProperties props) {
        this.db = db;
        this.mapper = mapper;
        this.journeysTable = props.aws().tablePrefix() + "Journeys";
        this.updatesTable = props.aws().tablePrefix() + "JourneyUpdates";
    }

    @Override
    public void save(Journey j) {
        db.putItem(PutItemRequest.builder().tableName(journeysTable)
                .item(Map.of("journeyId", s(j.journeyId()), "data", s(write(j)))).build());
    }

    @Override
    public Optional<Journey> findById(String id) {
        GetItemResponse r = db.getItem(GetItemRequest.builder().tableName(journeysTable)
                .key(Map.of("journeyId", s(id))).consistentRead(true).build());
        if (r.item() == null || r.item().isEmpty()) return Optional.empty();
        return Optional.of(read(r.item().get("data").s(), Journey.class));
    }

    @Override
    public void saveUpdate(JourneyUpdate u) {
        db.putItem(PutItemRequest.builder().tableName(updatesTable).item(Map.of(
                "journeyId", s(u.journeyId()),
                "updateTimestamp", s(TimeUtil.sortKey(u.updateTimestamp())),
                "data", s(write(u)))).build());
    }

    @Override
    public List<JourneyUpdate> findUpdates(String journeyId, int limit) {
        return db.query(QueryRequest.builder().tableName(updatesTable)
                        .keyConditionExpression("journeyId = :j")
                        .expressionAttributeValues(Map.of(":j", s(journeyId)))
                        .scanIndexForward(false).limit(limit).build())
                .items().stream().map(i -> read(i.get("data").s(), JourneyUpdate.class)).toList();
    }

    private static AttributeValue s(String v) { return AttributeValue.builder().s(v).build(); }

    private String write(Object o) {
        try { return mapper.writeValueAsString(o); }
        catch (JsonProcessingException e) { throw new IllegalStateException("Cannot serialise record", e); }
    }

    private <T> T read(String json, Class<T> type) {
        try { return mapper.readValue(json, type); }
        catch (JsonProcessingException e) { throw new IllegalStateException("Cannot read stored record", e); }
    }
}
