package com.team_monk.backend.port;

import com.team_monk.backend.domain.model.JourneyUpdate;

import java.util.List;

public interface JourneyUpdateRepository {
    JourneyUpdate append(JourneyUpdate update);

    List<JourneyUpdate> findByJourneyId(String journeyId);
}
