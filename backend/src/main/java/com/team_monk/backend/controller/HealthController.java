package com.team_monk.backend.controller;

import com.team_monk.backend.dto.HealthResponse;
import com.team_monk.backend.dto.HealthStatus;
import com.team_monk.backend.service.HealthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes service liveness and component health status for platform probes and clients.
 */
@RestController
public class HealthController {

    private final HealthService healthService;

    public HealthController(HealthService healthService) {
        this.healthService = healthService;
    }

    @GetMapping({"/health", "/api/health"})
    public ResponseEntity<HealthResponse> health() {
        HealthResponse response = healthService.getHealth();
        HttpStatus httpStatus = response.status() == HealthStatus.DOWN
                ? HttpStatus.SERVICE_UNAVAILABLE
                : HttpStatus.OK;
        return ResponseEntity.status(httpStatus).body(response);
    }
}
