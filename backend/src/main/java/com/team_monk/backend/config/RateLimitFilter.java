package com.team_monk.backend.config;

import com.team_monk.backend.exception.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bounded per-client fixed-window rate limiter protecting pass creation, verification, and simulation endpoints.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MILLIS = 60_000L;

    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final int maxRequestsPerMinute;
    private final Map<String, WindowCounter> counters;

    public RateLimitFilter(AppProperties properties, ObjectMapper objectMapper, ObjectProvider<Clock> clockProvider) {
        this.objectMapper = objectMapper;
        this.clock = clockProvider.getIfAvailable(Clock::systemDefaultZone);
        this.maxRequestsPerMinute = Math.max(1, properties.rateLimit().maxRequestsPerMinute());
        int maxTracked = Math.max(100, properties.rateLimit().maxTrackedClients());
        this.counters = Collections.synchronizedMap(new LinkedHashMap<>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, WindowCounter> eldest) {
                return size() > maxTracked;
            }
        });
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (uri == null) {
            return true;
        }
        boolean isCreateJourney = "POST".equalsIgnoreCase(request.getMethod()) && uri.equals("/api/journeys");
        return !(isCreateJourney
                || uri.equals("/api/passes")
                || uri.startsWith("/api/passes/verify/")
                || uri.equals("/api/simulation/fog"));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String clientKey = resolveClientKey(request);
        long nowMs = clock.millis();

        boolean allowed;
        synchronized (counters) {
            WindowCounter current = counters.get(clientKey);
            if (current == null || nowMs - current.windowStartMs() >= WINDOW_MILLIS) {
                counters.put(clientKey, new WindowCounter(nowMs, 1));
                allowed = true;
            } else if (current.count() < maxRequestsPerMinute) {
                counters.put(clientKey, new WindowCounter(current.windowStartMs(), current.count() + 1));
                allowed = true;
            } else {
                allowed = false;
            }
        }

        if (!allowed) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader("Retry-After", "60");
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            ApiError error = new ApiError(
                    OffsetDateTime.now(clock),
                    HttpStatus.TOO_MANY_REQUESTS.value(),
                    "RATE_LIMIT_EXCEEDED",
                    "Too many requests; please retry after a short pause.",
                    List.of()
            );
            response.getWriter().write(objectMapper.writeValueAsString(error));
            return;
        }

        filterChain.doFilter(request, response);
    }

    private static String resolveClientKey(HttpServletRequest request) {
        // Use socket address directly so untrusted clients cannot spoof X-Forwarded-For to bypass limits.
        String remote = request.getRemoteAddr();
        return remote != null && !remote.isBlank() ? remote : "unknown";
    }

    private record WindowCounter(long windowStartMs, int count) {
    }
}
