package com.team_monk.backend.port;

import com.team_monk.backend.domain.model.Journey;
import com.team_monk.backend.domain.model.RiskStatus;
import com.team_monk.backend.domain.risk.RiskResult;

/**
 * Outbound port for sending alerts when a journey's risk state meaningfully changes.
 */
public interface AlertNotifier {
    String channelName();

    void sendRiskTransition(Journey journey, RiskStatus previousStatus, RiskResult currentRisk);
}
