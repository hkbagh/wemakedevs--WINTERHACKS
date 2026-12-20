package com.team_monk.backend.adapter.external;

import com.team_monk.backend.config.AppProperties;
import com.team_monk.backend.domain.model.Station;
import com.team_monk.backend.domain.model.WeatherSnapshot;
import com.team_monk.backend.port.LocationGeocoder;
import com.team_monk.backend.port.WeatherProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

/**
 * Fetches hourly weather and visibility forecasts from Open-Meteo with explicit forecast attribution.
 */
@Component
public class OpenMeteoWeatherProvider implements WeatherProvider {

    private static final Logger log = LoggerFactory.getLogger(OpenMeteoWeatherProvider.class);
    private static final String SOURCE = "Open-Meteo forecast API";
    private static final String OBSERVATION_TYPE = "Forecast/model (not station sensor)";
    private static final double DEFAULT_DELHI_LAT = 28.64;
    private static final double DEFAULT_DELHI_LON = 77.21;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final JsonStationDirectory stations;
    private final LocationGeocoder geocoder;
    private final AppProperties properties;
    private final Clock clock;

    @Autowired
    public OpenMeteoWeatherProvider(
            ObjectMapper objectMapper,
            JsonStationDirectory stations,
            LocationGeocoder geocoder,
            AppProperties properties,
            Clock clock
    ) {
        this(buildRestClient(properties.weather().timeoutMs()), objectMapper, stations, geocoder, properties, clock);
    }

    OpenMeteoWeatherProvider(
            RestClient restClient,
            ObjectMapper objectMapper,
            JsonStationDirectory stations,
            AppProperties properties,
            Clock clock
    ) {
        this(restClient, objectMapper, stations, (q, limit) -> java.util.List.of(), properties, clock);
    }

    OpenMeteoWeatherProvider(
            RestClient restClient,
            ObjectMapper objectMapper,
            JsonStationDirectory stations,
            LocationGeocoder geocoder,
            AppProperties properties,
            Clock clock
    ) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.stations = stations;
        this.geocoder = geocoder;
        this.properties = properties;
        this.clock = clock;
    }

    private static RestClient buildRestClient(int timeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeoutMs);
        factory.setReadTimeout(timeoutMs);
        return RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public WeatherSnapshot getWeather(String location, Double latitude, Double longitude) {
        Coordinates coords = resolveCoordinates(location, latitude, longitude);
        OffsetDateTime now = OffsetDateTime.now(clock);
        try {
            URI uri = UriComponentsBuilder.fromUriString(properties.weather().baseUrl())
                    .queryParam("latitude", coords.lat())
                    .queryParam("longitude", coords.lon())
                    .queryParam("hourly", "visibility,temperature_2m,relative_humidity_2m,weather_code")
                    .queryParam("timezone", properties.weather().timezone())
                    .queryParam("forecast_days", 1)
                    .build()
                    .encode()
                    .toUri();

            String body = restClient.get().uri(uri).retrieve().body(String.class);
            if (body == null || body.isBlank()) {
                return unavailable(coords, now);
            }
            JsonNode hourly = objectMapper.readTree(body).path("hourly");
            JsonNode times = hourly.path("time");
            if (!times.isArray() || times.isEmpty()) {
                return unavailable(coords, now);
            }

            int idx = pickNearestHourIndex(times, now);
            Integer visibility = intAt(hourly.path("visibility"), idx);
            Double temperature = doubleAt(hourly.path("temperature_2m"), idx);
            Integer humidity = intAt(hourly.path("relative_humidity_2m"), idx);
            Integer weatherCode = intAt(hourly.path("weather_code"), idx);
            OffsetDateTime forecastTime = parseForecastTime(times.get(idx).asString(), now.getOffset());

            return new WeatherSnapshot(
                    coords.label(),
                    coords.lat(),
                    coords.lon(),
                    true,
                    visibility,
                    temperature,
                    humidity,
                    weatherCode,
                    OBSERVATION_TYPE,
                    SOURCE,
                    forecastTime,
                    false
            );
        } catch (RuntimeException ex) {
            log.warn("Open-Meteo lookup failed for {}: {}", coords.label(), ex.getClass().getSimpleName());
            return unavailable(coords, now);
        }
    }

    private WeatherSnapshot unavailable(Coordinates coords, OffsetDateTime now) {
        return new WeatherSnapshot(
                coords.label(),
                coords.lat(),
                coords.lon(),
                false,
                null,
                null,
                null,
                null,
                OBSERVATION_TYPE,
                SOURCE + " (unavailable)",
                now,
                false
        );
    }

    private Coordinates resolveCoordinates(String location, Double latitude, Double longitude) {
        if (latitude != null && longitude != null) {
            String label = location != null && !location.isBlank() ? location.trim() : latitude + "," + longitude;
            return new Coordinates(label, latitude, longitude);
        }
        Optional<Station> found = stations.find(location);
        if (found.isPresent()) {
            Station s = found.get();
            return new Coordinates(s.name(), s.lat(), s.lon());
        }
        if (location != null && !location.isBlank() && geocoder != null) {
            java.util.List<Station> remote = geocoder.search(location.trim(), 1);
            if (!remote.isEmpty()) {
                Station g = remote.getFirst();
                return new Coordinates(g.name(), g.lat(), g.lon());
            }
        }
        String label = location != null && !location.isBlank() ? location.trim() : "Delhi";
        return new Coordinates(label, DEFAULT_DELHI_LAT, DEFAULT_DELHI_LON);
    }

    private static int pickNearestHourIndex(JsonNode times, OffsetDateTime now) {
        String targetPrefix = now.toLocalDateTime().withMinute(0).withSecond(0).withNano(0).toString();
        for (int i = 0; i < times.size(); i++) {
            String entry = times.get(i).asString();
            if (entry.startsWith(targetPrefix.substring(0, Math.min(13, targetPrefix.length())))) {
                return i;
            }
        }
        return 0;
    }

    private static OffsetDateTime parseForecastTime(String raw, ZoneOffset offset) {
        try {
            return LocalDateTime.parse(raw).atOffset(offset);
        } catch (RuntimeException ex) {
            return OffsetDateTime.now(offset);
        }
    }

    private static Integer intAt(JsonNode array, int index) {
        if (!array.isArray() || index >= array.size() || array.get(index).isNull()) {
            return null;
        }
        return (int) Math.round(array.get(index).asDouble());
    }

    private static Double doubleAt(JsonNode array, int index) {
        if (!array.isArray() || index >= array.size() || array.get(index).isNull()) {
            return null;
        }
        return array.get(index).asDouble();
    }

    private record Coordinates(String label, double lat, double lon) {
    }
}
