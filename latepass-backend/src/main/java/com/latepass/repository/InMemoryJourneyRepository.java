package com.latepass.repository;

import com.latepass.model.Journey;
import com.latepass.model.JourneyUpdate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Repository
@ConditionalOnProperty(name = "latepass.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryJourneyRepository implements JourneyRepository {
    private final Map<String, Journey> journeys = new ConcurrentHashMap<>();
    private final Map<String, List<JourneyUpdate>> updates = new ConcurrentHashMap<>();

    @Override public void save(Journey j) { journeys.put(j.journeyId(), j); }

    @Override public Optional<Journey> findById(String id) { return Optional.ofNullable(journeys.get(id)); }

    @Override public void saveUpdate(JourneyUpdate u) {
        updates.computeIfAbsent(u.journeyId(), k -> new CopyOnWriteArrayList<>()).add(u);
    }

    @Override public List<JourneyUpdate> findUpdates(String journeyId, int limit) {
        return updates.getOrDefault(journeyId, List.of()).stream()
                .sorted(Comparator.comparing(JourneyUpdate::updateTimestamp).reversed())
                .limit(limit).toList();
    }
}
