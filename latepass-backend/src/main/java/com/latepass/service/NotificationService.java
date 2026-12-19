package com.latepass.service;

import com.latepass.config.AppProperties;
import com.latepass.dto.Dtos.RiskResponse;
import com.latepass.model.Journey;
import com.latepass.model.RiskStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.PublishRequest;

import java.time.Clock;
import java.time.OffsetDateTime;

/**
 * Sends an alert only when the risk state CHANGES into Warning / High Risk / Missed (plan step 6).
 * Without an SNS topic configured the alert is in-app only (the risk response carries an "alert").
 */
@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final ObjectProvider<SnsClient> sns;
    private final AppProperties props;
    private final Clock clock;

    public NotificationService(ObjectProvider<SnsClient> sns, AppProperties props, Clock clock) {
        this.sns = sns;
        this.props = props;
        this.clock = clock;
    }

    /** Returns the journey with its "last notified" state updated when appropriate. */
    public Journey maybeNotify(Journey journey, RiskResponse risk) {
        RiskStatus now = risk.status();
        if (now == journey.lastNotifiedStatus()) return journey;          // unchanged -> no repeat alert

        boolean needsAlert = now == RiskStatus.WARNING || now == RiskStatus.HIGH_RISK || now == RiskStatus.MISSED;
        if (needsAlert && !publish(journey, risk)) {
            return journey;      // delivery failed: keep old state so it is retried; journey data stays intact
        }
        return journey.withNotified(now, OffsetDateTime.now(clock));
    }

    private boolean publish(Journey j, RiskResponse risk) {
        SnsClient client = sns.getIfAvailable();
        String topic = props.aws().snsTopicArn();
        if (client == null || topic == null || topic.isBlank()) {
            log.info("[in-app alert] journey {} is {}", j.journeyId(), risk.status());
            return true;
        }
        try {
            String text = "Late Pass alert: " + j.origin() + " > " + j.transferStation() + " > " + j.destination()
                    + " is now " + risk.status() + ". Remaining buffer: " + risk.remainingBufferMinutes() + " min."
                    + (risk.simulation() ? " (SIMULATION)" : "");
            client.publish(PublishRequest.builder().topicArn(topic)
                    .subject("Late Pass: connection " + risk.status()).message(text).build());
            return true;
        } catch (Exception e) {
            log.error("SNS publish failed for journey {}: {}", j.journeyId(), e.toString());
            return false;
        }
    }
}
