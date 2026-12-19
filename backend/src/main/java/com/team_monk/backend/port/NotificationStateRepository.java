package com.team_monk.backend.port;

import com.team_monk.backend.domain.model.NotificationStateRecord;

import java.util.Optional;

public interface NotificationStateRepository {
    Optional<NotificationStateRecord> findByJourneyId(String journeyId);

    NotificationStateRecord save(NotificationStateRecord state);
}
