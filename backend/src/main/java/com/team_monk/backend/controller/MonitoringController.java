package com.team_monk.backend.controller;

import com.team_monk.backend.config.AppProperties;
import com.team_monk.backend.dto.LatePassDtos.MonitorRunResponse;
import com.team_monk.backend.exception.ApiException;
import com.team_monk.backend.service.MonitoringService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Internal scheduled-monitoring trigger invoked by AWS EventBridge Scheduler + Lambda.
 */
@RestController
@RequestMapping("/api/internal/monitor")
public class MonitoringController {

    private static final Logger log = LoggerFactory.getLogger(MonitoringController.class);

    private final MonitoringService monitoringService;
    private final AppProperties properties;

    public MonitoringController(MonitoringService monitoringService, AppProperties properties) {
        this.monitoringService = monitoringService;
        this.properties = properties;
    }

    @PostMapping("/run")
    public MonitorRunResponse runScheduledCheck(
            @RequestHeader(value = "X-Monitor-Secret", required = false) String providedSecret
    ) {
        verifySecret(providedSecret);
        return monitoringService.runScheduledChecks();
    }

    private void verifySecret(String providedSecret) {
        String expected = properties.monitor().secret();
        boolean awsMode = "dynamodb".equalsIgnoreCase(properties.storage().mode())
                || (properties.aws().sns() != null && properties.aws().sns().enabled());

        if (expected == null || expected.isBlank()) {
            if (awsMode) {
                throw ApiException.forbidden("MONITOR_TRIGGER_SECRET must be configured in AWS mode");
            }
            log.warn("MONITOR_TRIGGER_SECRET is unset; allowing local monitor trigger");
            return;
        }
        String trimmedExpected = expected.trim();
        if (awsMode && trimmedExpected.length() < 24) {
            throw ApiException.forbidden("MONITOR_TRIGGER_SECRET must be at least 24 characters in AWS mode");
        }

        if (providedSecret == null || !MessageDigest.isEqual(
                trimmedExpected.getBytes(StandardCharsets.UTF_8),
                providedSecret.getBytes(StandardCharsets.UTF_8)
        )) {
            throw ApiException.forbidden("Invalid monitor trigger secret");
        }
    }
}
