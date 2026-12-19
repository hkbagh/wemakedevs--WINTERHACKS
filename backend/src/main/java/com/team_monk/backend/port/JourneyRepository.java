package com.team_monk.backend.port;

import com.team_monk.backend.domain.model.Journey;

import java.util.List;
import java.util.Optional;

public interface JourneyRepository {
    Journey save(Journey journey);

    Optional<Journey> findById(String journeyId);

    List<Journey> findAll();
}
