package com.team_monk.backend.adapter.external;

import com.team_monk.backend.domain.model.Station;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Loads known city/station coordinates from {@code sample-data/stations.json}.
 */
@Component
public class JsonStationDirectory {

    private final Map<String, Station> stationsByLowerName;

    public JsonStationDirectory(ObjectMapper objectMapper) {
        try (InputStream is = new ClassPathResource("sample-data/stations.json").getInputStream()) {
            List<Station> stations = objectMapper.readValue(is, new TypeReference<>() {
            });
            this.stationsByLowerName = stations.stream()
                    .collect(Collectors.toUnmodifiableMap(
                            s -> normalize(s.name()),
                            Function.identity(),
                            (first, second) -> first
                    ));
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load sample-data/stations.json", ex);
        }
    }

    public Optional<Station> find(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        String key = normalize(name);
        Station exact = stationsByLowerName.get(key);
        if (exact != null) {
            return Optional.of(exact);
        }
        if ("new delhi".equals(key)) {
            return Optional.ofNullable(stationsByLowerName.get("delhi"));
        }
        return Optional.empty();
    }

    private static String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }
}
