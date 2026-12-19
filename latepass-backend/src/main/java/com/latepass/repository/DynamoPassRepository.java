package com.latepass.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.latepass.config.AppProperties;
import com.latepass.model.LatePass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;

import java.util.Map;
import java.util.Optional;

@Repository
@ConditionalOnProperty(name = "latepass.storage", havingValue = "dynamodb")
public class DynamoPassRepository implements PassRepository {
    private final DynamoDbClient db;
    private final ObjectMapper mapper;
    private final String table;

    public DynamoPassRepository(DynamoDbClient db, ObjectMapper mapper, AppProperties props) {
        this.db = db;
        this.mapper = mapper;
        this.table = props.aws().tablePrefix() + "LatePasses";
    }

    @Override
    public void save(LatePass p) {
        try {
            db.putItem(PutItemRequest.builder().tableName(table).item(Map.of(
                    "passId", s(p.passId()),
                    "data", s(mapper.writeValueAsString(p)))).build());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialise pass", e);
        }
    }

    @Override
    public Optional<LatePass> findById(String id) {
        GetItemResponse r = db.getItem(GetItemRequest.builder().tableName(table)
                .key(Map.of("passId", s(id))).consistentRead(true).build());
        if (r.item() == null || r.item().isEmpty()) return Optional.empty();
        try {
            return Optional.of(mapper.readValue(r.item().get("data").s(), LatePass.class));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot read stored pass", e);
        }
    }

    private static AttributeValue s(String v) { return AttributeValue.builder().s(v).build(); }
}
