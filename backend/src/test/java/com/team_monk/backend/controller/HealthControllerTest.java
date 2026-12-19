package com.team_monk.backend.controller;

import com.team_monk.backend.dto.ComponentHealth;
import com.team_monk.backend.dto.HealthResponse;
import com.team_monk.backend.dto.HealthStatus;
import com.team_monk.backend.service.HealthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HealthController.class)
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private HealthService healthService;

    @Test
    void getHealthReturns200WithPayloadWhenUp() throws Exception {
        HealthResponse response = new HealthResponse(
                HealthStatus.UP,
                "backend",
                OffsetDateTime.of(2026, 12, 20, 3, 0, 0, 0, ZoneOffset.ofHoursMinutes(5, 30)),
                42L,
                Map.of("application", ComponentHealth.up())
        );
        when(healthService.getHealth()).thenReturn(response);

        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("backend"))
                .andExpect(jsonPath("$.uptimeSeconds").value(42))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.checks.application.status").value("UP"));
    }

    @Test
    void getApiHealthAliasReturns200WhenDegraded() throws Exception {
        HealthResponse response = new HealthResponse(
                HealthStatus.DEGRADED,
                "backend",
                OffsetDateTime.now(ZoneOffset.UTC),
                10L,
                Map.of("railwayProvider", ComponentHealth.degraded(Map.of("mode", "sample-fallback")))
        );
        when(healthService.getHealth()).thenReturn(response);

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DEGRADED"))
                .andExpect(jsonPath("$.checks.railwayProvider.status").value("DEGRADED"));
    }

    @Test
    void getHealthReturns503WhenDown() throws Exception {
        HealthResponse response = new HealthResponse(
                HealthStatus.DOWN,
                "backend",
                OffsetDateTime.now(ZoneOffset.UTC),
                15L,
                Map.of("database", ComponentHealth.down(Map.of("error", "ConnectException")))
        );
        when(healthService.getHealth()).thenReturn(response);

        mockMvc.perform(get("/health"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DOWN"))
                .andExpect(jsonPath("$.checks.database.status").value("DOWN"));
    }
}
