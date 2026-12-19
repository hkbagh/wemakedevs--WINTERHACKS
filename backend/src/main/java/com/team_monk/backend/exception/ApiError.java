package com.team_monk.backend.exception;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Standard JSON error payload returned by {@link GlobalExceptionHandler}.
 */
public record ApiError(
        OffsetDateTime timestamp,
        int status,
        String error,
        String message,
        List<String> details
) {
    public ApiError {
        details = details == null ? List.of() : List.copyOf(details);
    }
}
