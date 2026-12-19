package com.latepass.repository;

import com.latepass.model.LatePass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
@ConditionalOnProperty(name = "latepass.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryPassRepository implements PassRepository {
    private final Map<String, LatePass> passes = new ConcurrentHashMap<>();

    @Override public void save(LatePass p) { passes.put(p.passId(), p); }
    @Override public Optional<LatePass> findById(String id) { return Optional.ofNullable(passes.get(id)); }
}
