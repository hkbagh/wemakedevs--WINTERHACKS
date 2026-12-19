package com.team_monk.backend.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeDefinition;
import software.amazon.awssdk.services.dynamodb.model.BillingMode;
import software.amazon.awssdk.services.dynamodb.model.CreateTableRequest;
import software.amazon.awssdk.services.dynamodb.model.DescribeTableRequest;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.ResourceNotFoundException;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;

import java.util.ArrayList;
import java.util.List;

/**
 * Creates DynamoDB tables automatically when running against DynamoDB Local / LocalStack in dev mode.
 * Disabled in AWS production environments where CDK manages table lifecycle.
 */
@Component
@ConditionalOnProperty(name = "app.aws.dynamodb.auto-create-tables", havingValue = "true")
public class DynamoTableInitializer {

    private static final Logger log = LoggerFactory.getLogger(DynamoTableInitializer.class);

    private final DynamoDbClient client;
    private final AppProperties properties;

    public DynamoTableInitializer(DynamoDbClient client, AppProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    @PostConstruct
    public void ensureTablesExist() {
        AppProperties.Aws.DynamoDb cfg = properties.aws().dynamodb();
        ensureTable(cfg.journeysTable(), "journeyId", null);
        ensureTable(cfg.journeyUpdatesTable(), "journeyId", "updateTimestamp");
        ensureTable(cfg.passesTable(), "passId", null);
        ensureTable(cfg.notificationStateTable(), "journeyId", null);
    }

    private void ensureTable(String tableName, String hashKey, String rangeKey) {
        try {
            client.describeTable(DescribeTableRequest.builder().tableName(tableName).build());
        } catch (ResourceNotFoundException missing) {
            List<KeySchemaElement> keys = new ArrayList<>();
            List<AttributeDefinition> attrs = new ArrayList<>();

            keys.add(KeySchemaElement.builder().attributeName(hashKey).keyType(KeyType.HASH).build());
            attrs.add(AttributeDefinition.builder().attributeName(hashKey).attributeType(ScalarAttributeType.S).build());

            if (rangeKey != null) {
                keys.add(KeySchemaElement.builder().attributeName(rangeKey).keyType(KeyType.RANGE).build());
                attrs.add(AttributeDefinition.builder().attributeName(rangeKey).attributeType(ScalarAttributeType.S).build());
            }

            client.createTable(CreateTableRequest.builder()
                    .tableName(tableName)
                    .keySchema(keys)
                    .attributeDefinitions(attrs)
                    .billingMode(BillingMode.PAY_PER_REQUEST)
                    .build());
            log.info("Created local DynamoDB table {}", tableName);
        }
    }
}
