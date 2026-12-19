package com.team_monk.backend.adapter.persistence.dynamo;

import com.team_monk.backend.config.AppProperties;
import com.team_monk.backend.dto.ComponentHealth;
import com.team_monk.backend.service.HealthIndicator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.DescribeTableRequest;

import java.util.Map;

/**
 * Verifies connectivity to Amazon DynamoDB when {@code app.storage.mode=dynamodb} is active.
 */
@Component
@ConditionalOnProperty(name = "app.storage.mode", havingValue = "dynamodb")
public class DynamoDbHealthIndicator implements HealthIndicator {

    private final DynamoDbClient client;
    private final String journeysTable;

    public DynamoDbHealthIndicator(DynamoDbClient client, AppProperties properties) {
        this.client = client;
        this.journeysTable = properties.aws().dynamodb().journeysTable();
    }

    @Override
    public String name() {
        return "dynamodb";
    }

    @Override
    public ComponentHealth check() {
        try {
            client.describeTable(DescribeTableRequest.builder().tableName(journeysTable).build());
            return ComponentHealth.up(Map.of("table", journeysTable));
        } catch (RuntimeException ex) {
            return ComponentHealth.down(Map.of("table", journeysTable, "error", ex.getClass().getSimpleName()));
        }
    }
}
