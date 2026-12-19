package com.latepass.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.latepass.config.AppProperties;
import com.latepass.dto.Dtos.TrainStatus;
import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Train status = labelled sample data (+ fog simulation overlay).
 * EXTENSION POINT: to use a real railway API (e.g. RailRadar), call it at the top of getStatus(), return a
 * TrainStatus with sourceType "LIVE" on success, and fall through to the sample data on any failure.
 */
@Service
public class TrainStatusService {
    record SampleTrain(String number, String name, int normalDelayMinutes, Integer fogDelayMinutes) {}

    private final ObjectMapper mapper;
    private final AppProperties props;
    private final SimulationService simulation;
    private final Clock clock;
    private final Map<String, SampleTrain> trains = new HashMap<>();

    public TrainStatusService(ObjectMapper mapper, AppProperties props, SimulationService simulation, Clock clock) {
        this.mapper = mapper;
        this.props = props;
        this.simulation = simulation;
        this.clock = clock;
    }

    @PostConstruct
    void load() throws IOException {
        try (InputStream in = new ClassPathResource("sample-data/trains.json").getInputStream()) {
            List<SampleTrain> list = mapper.readValue(in, new TypeReference<>() {});
            list.forEach(t -> trains.put(t.number().toUpperCase(Locale.ROOT), t));
        }
    }

    public TrainStatus getStatus(String serviceNumber) {
        String number = serviceNumber.trim();
        SampleTrain known = trains.get(number.toUpperCase(Locale.ROOT));
        OffsetDateTime now = OffsetDateTime.now(clock);
        String name = known != null ? known.name() : "Service " + number;

        if (simulation.isEnabled()) {
            int delay = simulation.delayOverride() != null ? simulation.delayOverride()
                    : known != null && known.fogDelayMinutes() != null ? known.fogDelayMinutes()
                    : props.fog().delayMinutes();
            return new TrainStatus(number, name, delay, "Heavy fog (simulated)",
                    "SIMULATION - heavy fog scenario", "SIMULATION", now, true, true);
        }
        if (known != null) {
            return new TrainStatus(number, name, known.normalDelayMinutes(), null,
                    "Sample dataset (demo data, not live)", "SAMPLE", now, false, true);
        }
        if (props.sample().genericFallback()) {
            return new TrainStatus(number, name, props.sample().defaultNormalDelayMinutes(), null,
                    "Sample data - generic demo scenario (service not in dataset, not live)", "SAMPLE", now, false, true);
        }
        return new TrainStatus(number, name, null, null, "No data source available for this service", "NONE", null, false, false);
    }
}
