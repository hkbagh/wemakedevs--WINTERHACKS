package com.team_monk.backend.adapter.external;

import com.team_monk.backend.config.AppProperties;
import com.team_monk.backend.domain.model.TrainScheduleSample;
import com.team_monk.backend.domain.model.TrainStatusSnapshot;
import com.team_monk.backend.port.TrainStatusProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Provides train running status from an optional external provider with clearly labelled sample fallback.
 */
@Component
public class SampleTrainStatusProvider implements TrainStatusProvider {

    private static final Logger log = LoggerFactory.getLogger(SampleTrainStatusProvider.class);
    private static final String SAMPLE_SOURCE = "Demo railway dataset";

    private final Map<String, TrainScheduleSample> samples;
    private final AppProperties properties;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Autowired
    public SampleTrainStatusProvider(ObjectMapper objectMapper, AppProperties properties, Clock clock) {
        this(objectMapper, properties, buildRestClient(properties.railway().timeoutMs()), clock);
    }

    SampleTrainStatusProvider(ObjectMapper objectMapper, AppProperties properties, RestClient restClient, Clock clock) {
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.restClient = restClient;
        this.clock = clock;
        this.samples = loadSamples(objectMapper);
    }

    private static RestClient buildRestClient(int timeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeoutMs);
        factory.setReadTimeout(timeoutMs);
        return RestClient.builder().requestFactory(factory).build();
    }

    private static Map<String, TrainScheduleSample> loadSamples(ObjectMapper mapper) {
        try (InputStream is = new ClassPathResource("sample-data/trains.json").getInputStream()) {
            List<TrainScheduleSample> list = mapper.readValue(is, new TypeReference<>() {
            });
            return list.stream().collect(Collectors.toUnmodifiableMap(
                    TrainScheduleSample::number,
                    Function.identity(),
                    (first, second) -> first
            ));
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load sample-data/trains.json", ex);
        }
    }

    @Override
    public TrainStatusSnapshot getStatus(String trainNumber) {
        String number = trainNumber == null ? "" : trainNumber.trim();
        if (properties.railway().liveUrl() != null && !properties.railway().liveUrl().isBlank()) {
            TrainStatusSnapshot live = tryFetchLive(number);
            if (live != null) {
                return live;
            }
        }
        TrainScheduleSample sample = samples.get(number);
        String name = sample != null ? sample.name() : "Sample Service " + number;
        int delay = sample != null ? sample.normalDelayMinutes() : 0;
        String reason = delay > 0 ? "Minor operational delay (sample)" : "On schedule (sample)";
        return new TrainStatusSnapshot(
                number,
                name,
                true,
                delay,
                reason,
                SAMPLE_SOURCE,
                "SAMPLE",
                false,
                OffsetDateTime.now(clock)
        );
    }

    @Override
    public TrainStatusSnapshot getSimulatedFogStatus(String trainNumber, Integer customDelayMinutes) {
        String number = trainNumber == null ? "" : trainNumber.trim();
        TrainScheduleSample sample = samples.get(number);
        String name = sample != null ? sample.name() : "Sample Service " + number;
        int defaultFogDelay = sample != null
                ? sample.fogDelayMinutes()
                : properties.simulation().defaultFogDelayMinutes();
        int delay = customDelayMinutes != null ? customDelayMinutes : defaultFogDelay;
        return new TrainStatusSnapshot(
                number,
                name,
                true,
                delay,
                "Simulated dense winter fog delay",
                SAMPLE_SOURCE + " (Fog Simulation)",
                "SIMULATED",
                true,
                OffsetDateTime.now(clock)
        );
    }

    private TrainStatusSnapshot tryFetchLive(String number) {
        try {
            String url = properties.railway().liveUrl().replace("{number}", number);
            RestClient.RequestHeadersSpec<?> req = restClient.get().uri(url);
            if (properties.railway().apiKey() != null && !properties.railway().apiKey().isBlank()) {
                req = req.header("X-API-Key", properties.railway().apiKey());
            }
            String body = req.retrieve().body(String.class);
            if (body == null || body.isBlank()) {
                return null;
            }
            JsonNode root = objectMapper.readTree(body);
            if (!root.has("delayMinutes")) {
                return null;
            }
            int delay = root.path("delayMinutes").asInt();
            String name = root.path("name").asString("Train " + number);
            String reason = root.path("reason").asString("External provider report");
            String source = root.path("source").asString("Third-party railway API");
            OffsetDateTime updatedAt = root.hasNonNull("updatedAt")
                    ? OffsetDateTime.parse(root.path("updatedAt").asString())
                    : OffsetDateTime.now(clock);
            return new TrainStatusSnapshot(number, name, true, delay, reason, source, "LIVE", false, updatedAt);
        } catch (RuntimeException ex) {
            log.warn("Live railway provider failed for train {}: {}; falling back to sample data",
                    number, ex.getClass().getSimpleName());
            return null;
        }
    }
}
