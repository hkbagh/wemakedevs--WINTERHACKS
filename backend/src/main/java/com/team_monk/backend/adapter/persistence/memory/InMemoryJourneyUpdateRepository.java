package com.team_monk.backend.adapter.persistence.memory;

import com.team_monk.backend.domain.model.JourneyUpdate;
import com.team_monk.backend.port.JourneyUpdateRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Repository
@ConditionalOnProperty(name = "app.storage.mode", havingValue = "memory", matchIfMissing = true)
public class InMemoryJourneyUpdateRepository implements JourneyUpdateRepository {

    private final Map<String, List<JourneyUpdate>> store = new ConcurrentHashMap<>();

    @Override
    public JourneyUpdate append(JourneyUpdate update) {
        store.computeIfAbsent(update.journeyId(), k -> Collections.synchronizedList(new ArrayList<>()))
                .add(update);
        return update;
    }

    @Override
    public List<JourneyUpdate> findByJourneyId(String journeyId) {
        List<JourneyUpdate> list = store.get(journeyId);
        if (list == null) {
            return List.of();
        }
        synchronized (list) {
            return list.stream()
                    .sorted(Comparator.comparing(JourneyUpdate::updateTimestamp).reversed())
                    .toList();
        }
    }
}
