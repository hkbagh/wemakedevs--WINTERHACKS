package com.latepass.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.latepass.config.AppProperties;
import com.latepass.dto.Dtos.WeatherInfo;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Open-Meteo forecast/model data with a short cache and a clearly labelled sample fallback. */
@Service
public class WeatherService {
    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);
    private static final String SOURCE = "Open-Meteo forecast model (not a station sensor reading)";

    record Station(String name, double lat, double lon) {}
    private record Cached(WeatherInfo info, OffsetDateTime fetchedAt) {}

    private final RestClient client;
    private final ObjectMapper mapper;
    private final AppProperties props;
    private final SimulationService simulation;
    private final Clock clock;
    private final Map<String, Station> stations = new ConcurrentHashMap<>();
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    public WeatherService(RestClient weatherRestClient, ObjectMapper mapper, AppProperties props,
                          SimulationService simulation, Clock clock) {
        this.client = weatherRestClient;
        this.mapper = mapper;
        this.props = props;
        this.simulation = simulation;
        this.clock = clock;
    }

    @PostConstruct
    void load() throws IOException {
        try (InputStream in = new ClassPathResource("sample-data/stations.json").getInputStream()) {
            List<Station> list = mapper.readValue(in, new TypeReference<>() {});
            list.forEach(s -> stations.put(normalise(s.name()), s));
        }
    }

    public WeatherInfo get(String location, Double lat, Double lon) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        String label = location != null && !location.isBlank() ? location.trim()
                : lat != null && lon != null ? lat + "," + lon : "Unknown location";

        if (simulation.isEnabled()) {
            return new WeatherInfo(label, simulation.visibilityMeters(), 8.0, 96, "SIMULATED",
                    "SIMULATION - heavy fog scenario", now, now, true, false,
                    "Simulated visibility for demonstration. Not a real weather reading.");
        }

        Station st = lat != null && lon != null ? new Station(label, lat, lon)
                : location != null ? stations.get(normalise(location)) : null;

        if (props.weather().liveEnabled() && st != null) {
            String key = String.format(Locale.ROOT, "%.2f,%.2f", st.lat(), st.lon());
            Cached c = cache.get(key);
            if (c != null && Duration.between(c.fetchedAt(), now).toMinutes() < props.weather().cacheMinutes()) {
                return c.info();
            }
            try {
                WeatherInfo live = fetchLive(label, st, now);
                cache.put(key, new Cached(live, now));
                return live;
            } catch (Exception e) {
                log.warn("Open-Meteo unavailable ({}); using cached or sample data", e.toString());
                if (c != null) {
                    return c.info().withNote("Weather provider unreachable - showing data fetched at " + c.fetchedAt());
                }
            }
        }
        return sample(label, now, st == null && (lat == null || lon == null)
                ? "Location not recognised - showing sample weather." : "Live weather unavailable - showing sample weather.");
    }

    private WeatherInfo fetchLive(String label, Station st, OffsetDateTime now) {
        JsonNode root = client.get().uri(b -> b.path("/v1/forecast")
                        .queryParam("latitude", st.lat())
                        .queryParam("longitude", st.lon())
                        .queryParam("hourly", "visibility,temperature_2m,relative_humidity_2m")
                        .queryParam("timezone", clock.getZone().getId())
                        .queryParam("forecast_days", 1)
                        .build())
                .retrieve().body(JsonNode.class);
        if (root == null) throw new IllegalStateException("Empty response");

        JsonNode hourly = root.path("hourly");
        JsonNode times = hourly.path("time");
        String wanted = now.truncatedTo(ChronoUnit.HOURS).format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));
        int idx = 0;
        for (int i = 0; i < times.size(); i++) {
            if (wanted.equals(times.get(i).asText())) { idx = i; break; }
        }
        if (times.size() == 0) throw new IllegalStateException("No hourly data");

        JsonNode vis = hourly.path("visibility").path(idx);
        JsonNode temp = hourly.path("temperature_2m").path(idx);
        JsonNode hum = hourly.path("relative_humidity_2m").path(idx);
        OffsetDateTime forecastTime = LocalDateTime.parse(times.get(idx).asText()).atZone(clock.getZone()).toOffsetDateTime();
        return new WeatherInfo(label,
                vis.isNumber() ? (int) Math.round(vis.asDouble()) : null,
                temp.isNumber() ? temp.asDouble() : null,
                hum.isNumber() ? hum.asInt() : null,
                "FORECAST_MODEL", SOURCE, forecastTime, now, false, true, null);
    }

    private WeatherInfo sample(String label, OffsetDateTime now, String note) {
        return new WeatherInfo(label, props.sample().sampleVisibilityMeters(), 14.0, 70, "SAMPLE",
                "Sample data (demo data, not live)", now, now, false, false, note);
    }

    private static String normalise(String s) {
        String n = s.trim().toLowerCase(Locale.ROOT);
        return n.startsWith("new ") ? n.substring(4) : n;
    }
}
