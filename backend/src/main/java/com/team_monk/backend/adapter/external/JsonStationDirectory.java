package com.team_monk.backend.adapter.external;

import com.team_monk.backend.domain.model.Station;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Loads known city/station coordinates from {@code sample-data/stations.json} and provides ranked fuzzy lookup.
 */
@Component
public class JsonStationDirectory {

    private final List<Station> allStations;
    private final Map<String, Station> stationsByLowerName;
    private final Map<String, Station> stationsByLowerCode;

    public JsonStationDirectory(ObjectMapper objectMapper) {
        try (InputStream is = new ClassPathResource("sample-data/stations.json").getInputStream()) {
            List<Station> stations = objectMapper.readValue(is, new TypeReference<>() {
            });
            this.allStations = List.copyOf(stations);
            this.stationsByLowerName = stations.stream()
                    .collect(Collectors.toUnmodifiableMap(
                            s -> normalize(s.name()),
                            Function.identity(),
                            (first, second) -> first
                    ));
            this.stationsByLowerCode = stations.stream()
                    .filter(s -> s.code() != null && !s.code().isBlank())
                    .collect(Collectors.toUnmodifiableMap(
                            s -> normalize(s.code()),
                            Function.identity(),
                            (first, second) -> first
                    ));
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load sample-data/stations.json", ex);
        }
    }

    public Optional<Station> find(String nameOrCode) {
        if (nameOrCode == null || nameOrCode.isBlank()) {
            return Optional.empty();
        }
        String key = normalize(nameOrCode);
        Station exactName = stationsByLowerName.get(key);
        if (exactName != null) {
            return Optional.of(exactName);
        }
        Station exactCode = stationsByLowerCode.get(key);
        if (exactCode != null) {
            return Optional.of(exactCode);
        }
        for (Station s : allStations) {
            for (String alias : s.aliases()) {
                if (normalize(alias).equals(key)) {
                    return Optional.of(s);
                }
            }
        }
        if ("new delhi".equals(key)) {
            return Optional.ofNullable(stationsByLowerName.get("delhi"));
        }
        return Optional.empty();
    }

    public List<Station> search(String query, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 20));
        if (query == null || query.isBlank()) {
            return allStations.stream().limit(safeLimit).toList();
        }
        String q = normalize(query);
        return allStations.stream()
                .map(station -> new ScoredStation(station, scoreMatch(station, q)))
                .filter(entry -> entry.score() > 0)
                .sorted(Comparator.comparingInt(ScoredStation::score).reversed()
                        .thenComparing(entry -> entry.station().name()))
                .limit(safeLimit)
                .map(ScoredStation::station)
                .toList();
    }

    private static int scoreMatch(Station station, String q) {
        String name = normalize(station.name());
        String code = station.code() == null ? "" : normalize(station.code());
        String state = station.state() == null ? "" : normalize(station.state());

        if (!code.isEmpty() && code.equals(q)) {
            return 100;
        }
        if (name.equals(q)) {
            return 95;
        }
        for (String alias : station.aliases()) {
            if (normalize(alias).equals(q)) {
                return 92;
            }
        }
        if (name.startsWith(q) || (!code.isEmpty() && code.startsWith(q))) {
            return 80;
        }
        for (String alias : station.aliases()) {
            if (normalize(alias).startsWith(q)) {
                return 75;
            }
        }
        if (name.contains(q) || state.contains(q)) {
            return 60;
        }
        for (String alias : station.aliases()) {
            if (normalize(alias).contains(q)) {
                return 55;
            }
        }
        if (q.length() >= 4 && levenshteinDistance(name, q) <= 2) {
            return 40;
        }
        return 0;
    }

    private static int levenshteinDistance(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] curr = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            curr[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(Math.min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev;
            prev = curr;
            curr = tmp;
        }
        return prev[b.length()];
    }

    private static String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private record ScoredStation(Station station, int score) {
    }
}
