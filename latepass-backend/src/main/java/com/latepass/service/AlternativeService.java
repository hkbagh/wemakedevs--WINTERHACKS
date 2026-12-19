package com.latepass.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.latepass.dto.Dtos.Alternative;
import com.latepass.dto.Dtos.AlternativesResponse;
import com.latepass.dto.Dtos.RiskResponse;
import com.latepass.model.Journey;
import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Alternatives come from a prepared sample schedule. No seat availability is ever claimed. */
@Service
public class AlternativeService {
    private static final String SOURCE = "Sample schedule dataset (demo data, not live)";
    private static final String AVAILABILITY = "Schedule only - seat availability not confirmed";
    private static final String DISCLAIMER =
            "Sample schedules for demonstration. Check the operator before travelling; seats are not guaranteed.";

    record SampleAlt(String id, String type, String name, String serviceNumber,
                     String fromCity, String toCity, String departure, String arrival) {}

    private final ObjectMapper mapper;
    private final Clock clock;
    private List<SampleAlt> all = List.of();

    public AlternativeService(ObjectMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    @PostConstruct
    void load() throws IOException {
        try (InputStream in = new ClassPathResource("sample-data/alternatives.json").getInputStream()) {
            all = mapper.readValue(in, new TypeReference<>() {});
        }
    }

    public AlternativesResponse find(Journey j, RiskResponse risk) {
        boolean haveExpected = risk.expectedArrival() != null;
        OffsetDateTime base = haveExpected ? risk.expectedArrival() : j.firstLeg().scheduledTime();
        OffsetDateTime earliest = base.plusMinutes(j.transferMinutes());
        String basis = haveExpected
                ? "Expected arrival plus " + j.transferMinutes() + " min transfer time"
                : "Scheduled arrival plus " + j.transferMinutes() + " min transfer time (no delay data available)";

        LocalDate day = j.connectingLeg().scheduledTime().toLocalDate();
        List<Alternative> out = new ArrayList<>();
        for (SampleAlt a : all) {
            if (!normalise(a.fromCity()).equals(normalise(j.transferStation()))
                    || !normalise(a.toCity()).equals(normalise(j.destination()))) continue;
            for (int offset = 0; offset <= 1; offset++) {
                OffsetDateTime dep = LocalTime.parse(a.departure()).atDate(day.plusDays(offset))
                        .atZone(clock.getZone()).toOffsetDateTime();
                if (dep.isBefore(earliest)) continue;
                OffsetDateTime arr = LocalTime.parse(a.arrival()).atDate(day.plusDays(offset))
                        .atZone(clock.getZone()).toOffsetDateTime();
                if (!arr.isAfter(dep)) arr = arr.plusDays(1);   // overnight service
                out.add(new Alternative(a.id(), a.type(), a.name(), a.serviceNumber(), a.fromCity(), a.toCity(),
                        dep, arr, Duration.between(earliest, dep).toMinutes(), SOURCE, AVAILABILITY));
            }
        }
        out.sort(Comparator.comparing(Alternative::departureTime));
        List<Alternative> top = out.stream().limit(5).toList();

        String message = top.isEmpty()
                ? "No sample services found from " + j.transferStation() + " to " + j.destination() + " after " + earliest.toLocalTime() + "."
                : "Next sample services from " + j.transferStation() + " after your earliest possible boarding time.";
        return new AlternativesResponse(j.journeyId(), j.transferStation(), j.destination(), risk.status(), earliest,
                basis, SOURCE, true, top, message, DISCLAIMER);
    }

    private static String normalise(String s) {
        String n = s.trim().toLowerCase(Locale.ROOT);
        return n.startsWith("new ") ? n.substring(4) : n;
    }
}
