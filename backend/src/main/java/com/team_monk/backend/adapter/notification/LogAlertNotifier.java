package com.team_monk.backend.adapter.notification;

import com.team_monk.backend.domain.model.Journey;
import com.team_monk.backend.domain.model.RiskStatus;
import com.team_monk.backend.domain.risk.RiskResult;
import com.team_monk.backend.port.AlertNotifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Local/development notifier logging risk state transitions when Amazon SNS is disabled.
 */
@Component
@ConditionalOnProperty(name = "app.aws.sns.enabled", havingValue = "false", matchIfMissing = true)
public class LogAlertNotifier implements AlertNotifier {

    private static final Logger log = LoggerFactory.getLogger(LogAlertNotifier.class);

    @Override
    public String channelName() {
        return "IN_APP_LOG";
    }

    @Override
    public void sendRiskTransition(Journey journey, RiskStatus previousStatus, RiskResult currentRisk) {
        log.info(
                "ALERT [{}] journeyId={} route={}->{}->{} status={}->{} remainingBufferMin={}",
                channelName(),
                journey.journeyId(),
                journey.origin(),
                journey.transferStation(),
                journey.destination(),
                previousStatus,
                currentRisk.status(),
                currentRisk.remainingBufferMinutes()
        );
    }
}
