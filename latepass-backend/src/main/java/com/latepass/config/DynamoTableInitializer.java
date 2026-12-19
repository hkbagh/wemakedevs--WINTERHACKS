package com.latepass.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.util.ArrayList;
import java.util.List;

/** Creates the three tables on first start when latepass.aws.auto-create-tables=true (needs dynamodb:CreateTable). */
@Component
@ConditionalOnProperty(name = "latepass.storage", havingValue = "dynamodb")
public class DynamoTableInitializer {
    private static final Logger log = LoggerFactory.getLogger(DynamoTableInitializer.class);

    private final DynamoDbClient db;
    private final AppProperties props;

    public DynamoTableInitializer(DynamoDbClient db, AppProperties props) {
        this.db = db;
        this.props = props;
    }

    @PostConstruct
    void init() {
        if (!props.aws().autoCreateTables()) return;
        String p = props.aws().tablePrefix();
        ensure(p + "Journeys", "journeyId", null);
        ensure(p + "JourneyUpdates", "journeyId", "updateTimestamp");
        ensure(p + "LatePasses", "passId", null);
    }

    private void ensure(String table, String partitionKey, String sortKey) {
        try {
            db.describeTable(DescribeTableRequest.builder().tableName(table).build());
            return;
        } catch (ResourceNotFoundException notFound) {
            // create below
        }
        List<KeySchemaElement> keys = new ArrayList<>();
        List<AttributeDefinition> attrs = new ArrayList<>();
        keys.add(KeySchemaElement.builder().attributeName(partitionKey).keyType(KeyType.HASH).build());
        attrs.add(AttributeDefinition.builder().attributeName(partitionKey).attributeType(ScalarAttributeType.S).build());
        if (sortKey != null) {
            keys.add(KeySchemaElement.builder().attributeName(sortKey).keyType(KeyType.RANGE).build());
            attrs.add(AttributeDefinition.builder().attributeName(sortKey).attributeType(ScalarAttributeType.S).build());
        }
        try {
            db.createTable(CreateTableRequest.builder()
                    .tableName(table).keySchema(keys).attributeDefinitions(attrs)
                    .billingMode(BillingMode.PAY_PER_REQUEST).build());
        } catch (ResourceInUseException raced) {
            // another instance created it first
        }
        db.waiter().waitUntilTableExists(DescribeTableRequest.builder().tableName(table).build());
        log.info("Created DynamoDB table {}", table);
    }
}
