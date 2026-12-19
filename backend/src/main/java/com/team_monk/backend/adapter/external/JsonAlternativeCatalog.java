package com.team_monk.backend.adapter.external;

import com.team_monk.backend.domain.model.AlternativeOption;
import com.team_monk.backend.port.AlternativeCatalog;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;

/**
 * Loads prepared alternative train and bus schedules from {@code sample-data/alternatives.json}.
 */
@Component
public class JsonAlternativeCatalog implements AlternativeCatalog {

    private final List<AlternativeOption> options;

    public JsonAlternativeCatalog(ObjectMapper objectMapper) {
        try (InputStream is = new ClassPathResource("sample-data/alternatives.json").getInputStream()) {
            this.options = List.copyOf(objectMapper.readValue(is, new TypeReference<>() {
            }));
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load sample-data/alternatives.json", ex);
        }
    }

    @Override
    public List<AlternativeOption> findRoute(String fromCity, String toCity) {
        String from = normalizeCity(fromCity);
        String to = normalizeCity(toCity);
        return options.stream()
                .filter(o -> normalizeCity(o.fromCity()).equals(from) && normalizeCity(o.toCity()).equals(to))
                .toList();
    }

    private static String normalizeCity(String city) {
        if (city == null) {
            return "";
        }
        String normalized = city.trim().toLowerCase(Locale.ROOT);
        if ("new delhi".equals(normalized)) {
            return "delhi";
        }
        return normalized;
    }
}
