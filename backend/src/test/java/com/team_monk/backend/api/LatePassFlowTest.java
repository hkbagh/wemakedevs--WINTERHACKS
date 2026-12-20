package com.team_monk.backend.api;

import com.team_monk.backend.domain.model.WeatherSnapshot;
import com.team_monk.backend.port.WeatherProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.monitor.secret=test-monitor-secret-123",
        "app.pass.signing-secret=test-signing-secret-for-flow-tests",
        "app.railway.live-url=",
        "app.railway.api-key="
})
@AutoConfigureMockMvc
class LatePassFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private WeatherProvider weatherProvider;

    @BeforeEach
    void setupWeatherStub() {
        when(weatherProvider.getWeather(any(), any(), any())).thenReturn(
                new WeatherSnapshot(
                        "Delhi", 28.64, 77.21, true, 1400, 13.0, 88, 3,
                        "Forecast/model (not station sensor)", "Open-Meteo forecast API",
                        OffsetDateTime.now(ZoneOffset.ofHoursMinutes(5, 30)), false
                )
        );
    }

    @Test
    void fullSambalpurDelhiJaipurWorkflowAndVerificationFlow() throws Exception {
        String createJourneyBody = """
                {
                  "origin": "Sambalpur",
                  "transferStation": "Delhi",
                  "destination": "Jaipur",
                  "firstLeg": {
                    "serviceType": "TRAIN",
                    "serviceNumber": "12014",
                    "scheduledArrival": "2026-12-20T10:00:00+05:30"
                  },
                  "connectingLeg": {
                    "serviceType": "BUS",
                    "serviceNumber": "RSRTC-110",
                    "scheduledDeparture": "2026-12-20T11:00:00+05:30"
                  },
                  "transferTimeMinutes": 15
                }
                """;

        MvcResult createdResult = mockMvc.perform(post("/api/journeys")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJourneyBody))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(jsonPath("$.journeyId").isNotEmpty())
                .andReturn();

        String journeyId = objectMapper.readTree(createdResult.getResponse().getContentAsString())
                .path("journeyId").asString();

        // 1. Normal scenario: train 12014 has 0m normal delay => 45m remaining buffer => SAFE
        mockMvc.perform(get("/api/journeys/{id}/risk", journeyId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SAFE"))
                .andExpect(jsonPath("$.usableBufferMinutes").value(45))
                .andExpect(jsonPath("$.remainingBufferMinutes").value(45))
                .andExpect(jsonPath("$.simulation").value(false));

        // 2. Enable Fog Simulation: 45m visibility, +75m delay => MISSED
        String fogOnBody = """
                {
                  "journeyId": "%s",
                  "enabled": true,
                  "visibilityMeters": 45,
                  "simulatedDelayMinutes": 75
                }
                """.formatted(journeyId);

        mockMvc.perform(post("/api/simulation/fog")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fogOnBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simulation").value(true))
                .andExpect(jsonPath("$.visibilityMeters").value(45))
                .andExpect(jsonPath("$.risk.status").value("MISSED"))
                .andExpect(jsonPath("$.risk.remainingBufferMinutes").value(-30));

        // 3. Alternatives from Delhi to Jaipur
        mockMvc.perform(get("/api/journeys/{id}/alternatives", journeyId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alternatives").isArray())
                .andExpect(jsonPath("$.alternatives[0].serviceNumber").isNotEmpty())
                .andExpect(jsonPath("$.alternatives[0].availabilityNote").value(org.hamcrest.Matchers.containsString("not confirmed")));

        // 4. Generate Late Pass (delay and simulation taken from server assessment)
        String passReqBody = """
                {
                  "journeyId": "%s",
                  "reason": "Heavy winter fog"
                }
                """.formatted(journeyId);

        MvcResult passResult = mockMvc.perform(post("/api/passes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(passReqBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pass.passId").isNotEmpty())
                .andExpect(jsonPath("$.pass.reportedDelayMinutes").value(75))
                .andExpect(jsonPath("$.pass.simulation").value(true))
                .andExpect(jsonPath("$.disclaimer").value(org.hamcrest.Matchers.containsString("not an official Indian Railways")))
                .andReturn();

        JsonNode passJson = objectMapper.readTree(passResult.getResponse().getContentAsString());
        String passId = passJson.path("pass").path("passId").asString();

        // 5. Public QR Verification
        mockMvc.perform(get("/api/passes/verify/{passId}", passId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED_BY_LATE_PASS"))
                .andExpect(jsonPath("$.simulation").value(true))
                .andExpect(jsonPath("$.pass.passId").value(passId));

        mockMvc.perform(get("/api/passes/verify/{passId}", "LP-nonexistent"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("INVALID"));

        // 6. Journey History contains 2 snapshots (baseline risk + fog simulation; alternatives/passes do not duplicate)
        mockMvc.perform(get("/api/journeys/{id}/history", journeyId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updates.length()").value(2));

        // 7. Scheduled Monitor Endpoint Guard & Execution
        mockMvc.perform(post("/api/internal/monitor/run"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/internal/monitor/run")
                        .header("X-Monitor-Secret", "test-monitor-secret-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.journeysEvaluated").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.alertsSkipped").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        mockMvc.perform(get("/api/journeys/{id}/history", journeyId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updates.length()").value(3));

        assertThat(passId).startsWith("LP-");
    }

    @Test
    void rejectsInvalidWeatherQueryAndInvalidJourneyInputWith400() throws Exception {
        mockMvc.perform(get("/api/weather"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));

        mockMvc.perform(post("/api/journeys")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }
}
