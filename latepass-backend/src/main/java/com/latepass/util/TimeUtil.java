package com.latepass.util;

import com.latepass.exception.ApiException;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public final class TimeUtil {
    private static final DateTimeFormatter SORT_KEY =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);

    private TimeUtil() {}

    /** Fixed-width UTC string that sorts chronologically (used as the DynamoDB sort key). */
    public static String sortKey(OffsetDateTime t) {
        return SORT_KEY.format(t.toInstant());
    }

    /**
     * Accepts "2026-12-21T10:00:00+05:30" (offset) or "2026-12-21T10:00" (local time, interpreted in the app zone).
     */
    public static OffsetDateTime parse(String value, ZoneId zone) {
        if (value == null || value.isBlank()) {
            throw ApiException.badRequest("A date-time value is required.");
        }
        String v = value.trim();
        try {
            return OffsetDateTime.parse(v).atZoneSameInstant(zone).toOffsetDateTime();
        } catch (DateTimeParseException ignored) {
            // fall through to local date-time
        }
        try {
            return LocalDateTime.parse(v).atZone(zone).toOffsetDateTime();
        } catch (DateTimeParseException e) {
            throw ApiException.badRequest(
                    "Invalid date-time '" + v + "'. Use ISO-8601, e.g. 2026-12-21T10:00 or 2026-12-21T10:00:00+05:30.");
        }
    }
}
