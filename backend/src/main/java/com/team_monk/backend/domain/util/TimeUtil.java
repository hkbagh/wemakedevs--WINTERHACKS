package com.team_monk.backend.domain.util;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;

/**
 * Date and time helpers supporting ISO-8601 timestamps and {@code HH:mm} schedule offsets.
 */
public final class TimeUtil {

    public static final ZoneOffset IST = ZoneOffset.ofHoursMinutes(5, 30);

    private TimeUtil() {
    }

    public static OffsetDateTime parseIsoOrLocalDateTime(String raw, ZoneOffset defaultOffset) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Timestamp must not be blank");
        }
        String trimmed = raw.trim();
        try {
            return OffsetDateTime.parse(trimmed);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(trimmed).atOffset(defaultOffset);
            } catch (DateTimeParseException ex) {
                throw new IllegalArgumentException("Invalid ISO-8601 timestamp: " + raw, ex);
            }
        }
    }

    /**
     * Resolves an {@code HH:mm} schedule time on or after {@code reference}, advancing by one day if earlier.
     */
    public static OffsetDateTime nextOccurrence(String hhmm, OffsetDateTime reference) {
        LocalTime time = LocalTime.parse(hhmm.trim());
        LocalDate date = reference.toLocalDate();
        OffsetDateTime candidate = OffsetDateTime.of(date, time, reference.getOffset());
        if (candidate.isBefore(reference)) {
            candidate = candidate.plusDays(1);
        }
        return candidate;
    }

    /**
     * Resolves arrival time for a schedule pair, advancing by one day if arrival wraps past midnight.
     */
    public static OffsetDateTime resolveArrival(String hhmm, OffsetDateTime departure) {
        LocalTime time = LocalTime.parse(hhmm.trim());
        OffsetDateTime candidate = OffsetDateTime.of(departure.toLocalDate(), time, departure.getOffset());
        if (candidate.isBefore(departure)) {
            candidate = candidate.plusDays(1);
        }
        return candidate;
    }

    public static long minutesBetween(OffsetDateTime start, OffsetDateTime end) {
        return Duration.between(start, end).toMinutes();
    }
}
