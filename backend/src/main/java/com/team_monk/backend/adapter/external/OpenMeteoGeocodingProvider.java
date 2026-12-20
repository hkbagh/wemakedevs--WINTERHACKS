package com.team_monk.backend.adapter.external;

import com.team_monk.backend.domain.model.Station;
import com.team_monk.backend.port.LocationGeocoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Keyless Open-Meteo Geocoding adapter with bounded in-memory caching for Indian cities and towns.
 */
@Component
public class OpenMeteoGeocodingProvider implements LocationGeocoder {

    private static final Logger log = LoggerFactory.getLogger(OpenMeteoGeocodingProvider.class);
    private static final int MAX_CACHE_ENTRIES = 500;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String baseUrl;
    private final Map<String, List<Station>> cache = Collections.synchronizedMap(
            new LinkedHashMap<>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, List<Station>> eldest) {
                    return size() > MAX_CACHE_ENTRIES;
                }
            }
    );

    @Autowired
    public OpenMeteoGeocodingProvider(
            ObjectMapper objectMapper,
            @Value("${app.geocoding.base-url:https://geocoding-api.open-meteo.com/v1/search}") String baseUrl,
            @Value("${app.weather.timeout-ms:4000}") int timeoutMs
    ) {
        this(buildRestClient(timeoutMs), objectMapper, baseUrl);
    }

    OpenMeteoGeocodingProvider(RestClient restClient, ObjectMapper objectMapper, String baseUrl) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.baseUrl = baseUrl;
    }

    private static RestClient buildRestClient(int timeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeoutMs);
        factory.setReadTimeout(timeoutMs);
        return RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public List<Station> search(String query, int limit) {
        if (query == null || query.trim().length() < 3) {
            return List.of();
        }
        String trimmed = query.trim();
        int safeLimit = Math.max(1, Math.min(limit, 10));
        String cacheKey = trimmed.toLowerCase(Locale.ROOT) + "|" + safeLimit;
        List<Station> cached = cache.get(cacheKey);
        if (cached != null) {
            return cached;
        }

        try {
            URI uri = UriComponentsBuilder.fromUriString(baseUrl)
                    .queryParam("name", trimmed)
                    .queryParam("count", safeLimit)
                    .queryParam("language", "en")
                    .queryParam("format", "json")
                    .queryParam("countryCode", "IN")
                    .build()
                    .encode()
                    .toUri();

            String body = restClient.get().uri(uri).retrieve().body(String.class);
            if (body == null || body.isBlank()) {
                return List.of();
            }

            JsonNode results = objectMapper.readTree(body).path("results");
            if (!results.isArray() || results.isEmpty()) {
                cache.put(cacheKey, List.of());
                return List.of();
            }

            List<Station> parsed = new ArrayList<>();
            for (JsonNode node : results) {
                String name = node.path("name").asString("").trim();
                if (name.isEmpty() || !node.hasNonNull("latitude") || !node.hasNonNull("longitude")) {
                    continue;
                }
                double lat = node.path("latitude").asDouble();
                double lon = node.path("longitude").asDouble();
                String admin1 = node.path("admin1").asString("").trim();
                parsed.add(new Station(name, lat, lon, null, admin1.isEmpty() ? "India" : admin1, List.of()));
            }
            List<Station> immutable = List.copyOf(parsed);
            cache.put(cacheKey, immutable);
            return immutable;
        } catch (RuntimeException ex) {
            log.warn("Open-Meteo geocoding failed for '{}': {}", trimmed, ex.getClass().getSimpleName());
            return List.of();
        }
    }
}
