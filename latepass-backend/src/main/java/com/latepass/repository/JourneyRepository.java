package com.latepass.repository;

import com.latepass.model.Journey;
import com.latepass.model.JourneyUpdate;

import java.util.List;
import java.util.Optional;

public interface JourneyRepository {
    void save(Journey journey);
    Optional<Journey> findById(String journeyId);
    void saveUpdate(JourneyUpdate update);
    /** Newest first. */
    List<JourneyUpdate> findUpdates(String journeyId, int limit);
}
