package com.team_monk.backend.adapter.persistence.dynamo;

import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Shared DynamoDB {@link AttributeValue} serialization and null-safe parsing helpers.
 */
final class DynamoAttributeSupport {

    private DynamoAttributeSupport() {
    }

    static void putString(Map<String, AttributeValue> item, String key, String value) {
        if (value != null) {
            item.put(key, AttributeValue.fromS(value));
        }
    }

    static void putNumber(Map<String, AttributeValue> item, String key, Number value) {
        if (value != null) {
            item.put(key, AttributeValue.fromN(value.toString()));
        }
    }

    static void putBool(Map<String, AttributeValue> item, String key, boolean value) {
        item.put(key, AttributeValue.fromBool(value));
    }

    static void putDateTime(Map<String, AttributeValue> item, String key, OffsetDateTime value) {
        if (value != null) {
            item.put(key, AttributeValue.fromS(value.toString()));
        }
    }

    static String str(Map<String, AttributeValue> item, String key) {
        AttributeValue v = item.get(key);
        return v != null ? v.s() : null;
    }

    static Integer intVal(Map<String, AttributeValue> item, String key) {
        AttributeValue v = item.get(key);
        return v != null && v.n() != null ? Integer.valueOf(v.n()) : null;
    }

    static Long longVal(Map<String, AttributeValue> item, String key) {
        AttributeValue v = item.get(key);
        return v != null && v.n() != null ? Long.valueOf(v.n()) : null;
    }

    static Double doubleVal(Map<String, AttributeValue> item, String key) {
        AttributeValue v = item.get(key);
        return v != null && v.n() != null ? Double.valueOf(v.n()) : null;
    }

    static boolean boolVal(Map<String, AttributeValue> item, String key) {
        AttributeValue v = item.get(key);
        return v != null && Boolean.TRUE.equals(v.bool());
    }

    static OffsetDateTime dateTime(Map<String, AttributeValue> item, String key) {
        String raw = str(item, key);
        return raw != null ? OffsetDateTime.parse(raw) : null;
    }
}
