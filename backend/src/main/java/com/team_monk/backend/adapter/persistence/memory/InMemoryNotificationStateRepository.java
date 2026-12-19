package com.team_monk.backend.adapter.persistence.memory;

import com.team_monk.backend.domain.model.NotificationStateRecord;
import com.team_monk.backend.port.NotificationStateRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
@ConditionalOnProperty(name = "app.storage.mode", havingValue = "memory", matchIfMissing = true)
public class InMemoryNotificationStateRepository implements NotificationStateRepository {

    private final Map<String, NotificationStateRecord> store = new ConcurrentHashMap<>();

    @Override
    public Optional<NotificationStateRecord> findByJourneyId(String journeyId) {
        return Optional.ofNullable(store.get(journeyId));
    }

    @Override
    public NotificationStateRecord save(NotificationStateRecord state) {
        store.put(state.journeyId(), state);
        return state;
    }
}
