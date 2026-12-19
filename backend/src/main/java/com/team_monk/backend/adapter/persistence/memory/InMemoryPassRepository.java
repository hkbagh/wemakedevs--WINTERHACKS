package com.team_monk.backend.adapter.persistence.memory;

import com.team_monk.backend.domain.model.LatePass;
import com.team_monk.backend.port.PassRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
@ConditionalOnProperty(name = "app.storage.mode", havingValue = "memory", matchIfMissing = true)
public class InMemoryPassRepository implements PassRepository {

    private final Map<String, LatePass> store = new ConcurrentHashMap<>();

    @Override
    public LatePass save(LatePass pass) {
        store.put(pass.passId(), pass);
        return pass;
    }

    @Override
    public Optional<LatePass> findById(String passId) {
        return Optional.ofNullable(store.get(passId));
    }
}
