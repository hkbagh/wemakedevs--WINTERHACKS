package com.latepass.api;

import com.jayway.jsonpath.JsonPath;
import com.latepass.model.LatePass;
import com.latepass.repository.PassRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The complete hackathon demo (plan section 17, end-to-end test) in one test, because fog state is global. */
@SpringBootTest
@AutoConfigureMockMvc
class LatePassFlowTest {
    @Autowired MockMvc mvc;
    @Autowired PassRepository passes;

    static final String JOURNEY = """
        {"origin":"Sambalpur","transferStation":"Delhi","destination":"Jaipur",
         "firstLeg":{"type":"TRAIN","serviceNumber":"12802","scheduledTime":"2026-12-21T10:00"},
         "connectingLeg":{"type":"BUS","serviceNumber":"SB-101","scheduledTime":"2026-12-21T11:00"},
         "transferMinutes":15}""";

    @AfterEach
    void fogOff() throws Exception {
        mvc.perform(post("/api/simulation/fog").contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}"));
    }

    @Test
    void fullDemoFlow() throws Exception {
        String body = mvc.perform(post("/api/journeys").contentType(MediaType.APPLICATION_JSON).content(JOURNEY))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(body, "$.journeyId");

        // 1. Fog OFF -> Safe
        mvc.perform(get("/api/journeys/" + id + "/risk"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SAFE"))
                .andExpect(jsonPath("$.simulation").value(false))
                .andExpect(jsonPath("$.remainingBufferMinutes").value(40));

        // 2. Fog ON -> same engine, High Risk, 45 m visibility, alternative offered
        mvc.perform(post("/api/simulation/fog").contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(true));
        mvc.perform(get("/api/journeys/" + id + "/risk"))
                .andExpect(jsonPath("$.status").value("HIGH_RISK"))
                .andExpect(jsonPath("$.simulation").value(true))
                .andExpect(jsonPath("$.expectedDelayMinutes").value(50))
                .andExpect(jsonPath("$.remainingBufferMinutes").value(-5))
                .andExpect(jsonPath("$.weather.visibilityMeters").value(45))
                .andExpect(jsonPath("$.alert.level").value("DANGER"));
        mvc.perform(get("/api/journeys/" + id + "/alternatives"))
                .andExpect(jsonPath("$.alternatives[0].serviceNumber").value("S-BUS-201"))
                .andExpect(jsonPath("$.alternatives[0].waitingMinutes").value(25))
                .andExpect(jsonPath("$.sample").value(true));

        // 3. Generate a Late Pass and verify it (public view carries no journeyId)
        String passBody = mvc.perform(post("/api/passes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"journeyId\":\"" + id + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pass.simulation").value(true))
                .andExpect(jsonPath("$.pass.reportedDelayMinutes").value(50))
                .andExpect(jsonPath("$.pass.journeyId").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        String passId = JsonPath.read(passBody, "$.pass.passId");
        String url = JsonPath.read(passBody, "$.verificationUrl");
        org.junit.jupiter.api.Assertions.assertTrue(url.endsWith("/verify/" + passId));

        mvc.perform(get("/api/passes/verify/" + passId))
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.simulation").value(true))
                .andExpect(jsonPath("$.pass.reportedDelayMinutes").value(50));

        // 4. Unknown pass -> INVALID
        mvc.perform(get("/api/passes/verify/LP-0000000000000000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("INVALID"));

        // 5. Altered stored record -> INTEGRITY_FAILED
        LatePass original = passes.findById(passId).orElseThrow();
        passes.save(original.withReportedDelayMinutes(5));
        mvc.perform(get("/api/passes/verify/" + passId))
                .andExpect(jsonPath("$.verificationStatus").value("INTEGRITY_FAILED"))
                .andExpect(jsonPath("$.pass").doesNotExist());

        // 6. History recorded the Safe -> High Risk change (and nothing duplicated)
        mvc.perform(get("/api/journeys/" + id + "/history"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].riskStatus").value("HIGH_RISK"));
    }

    @Test
    void validationAndNotFoundUseConsistentErrors() throws Exception {
        mvc.perform(post("/api/journeys").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.origin").exists());
        mvc.perform(get("/api/journeys/J-doesnotexist/risk"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void connectingServiceMustLeaveAfterArrival() throws Exception {
        String bad = JOURNEY.replace("2026-12-21T11:00", "2026-12-21T09:00");
        mvc.perform(post("/api/journeys").contentType(MediaType.APPLICATION_JSON).content(bad))
                .andExpect(status().isBadRequest());
    }
}
