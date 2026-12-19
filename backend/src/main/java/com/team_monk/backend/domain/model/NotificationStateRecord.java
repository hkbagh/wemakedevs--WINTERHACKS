package com.team_monk.backend.domain.model;

import java.time.OffsetDateTime;

/**
 * Persisted alert transition state preventing duplicate notifications for unchanged risk.
 */
public record NotificationStateRecord(
        String journeyId,
        RiskStatus lastNotifiedRiskStatus,
        OffsetDateTime lastNotificationTime,
        String notificationChannel,
        NotificationResult notificationResult,
        String detail
) {
}
