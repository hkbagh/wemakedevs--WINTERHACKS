package com.team_monk.backend.port;

import com.team_monk.backend.domain.model.TrainStatusSnapshot;

public interface TrainStatusProvider {
    TrainStatusSnapshot getStatus(String trainNumber);

    TrainStatusSnapshot getSimulatedFogStatus(String trainNumber, Integer customDelayMinutes);
}
