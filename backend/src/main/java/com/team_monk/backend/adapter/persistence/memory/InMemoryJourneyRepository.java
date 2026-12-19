package com.team_monk.backend.adapter.persistence.memory;

import com.team_monk.backend.domain.model.Journey;
import com.team_monk.backend.port.JourneyRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
@ConditionalOnProperty(name = "app.storage.mode", havingValue = "memory", matchIfMissing = true)
public class InMemoryJourneyRepository implements JourneyRepository {

    private final Map<String, Journey> store = new ConcurrentHashMap<>();

    @Override
    public Journey save(Journey journey) {
        store.put(journey.journeyId(), journey);
        return journey;
    }

    @Override
    public Optional<Journey> findById(String journeyId) {
        return Optional.ofNullable(store.get(journeyId));
    }

    @Override
    public List<Journey> findAll() {
        return List.copyOf(store.values());
    }
}
