package com.team_monk.backend.controller;

import com.team_monk.backend.domain.model.Station;
import com.team_monk.backend.port.LocationGeocoder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.railway.live-url=",
        "app.railway.api-key="
})
@AutoConfigureMockMvc
class LocationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LocationGeocoder locationGeocoder;

    @Test
    void searchesStationsAndResolvesRouteCoordinates() throws Exception {
        when(locationGeocoder.search(anyString(), anyInt()))
                .thenReturn(List.of(new Station("Siliguri", 26.72, 88.40, null, "West Bengal", List.of())));

        mockMvc.perform(get("/api/locations/search").param("q", "SBP"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].name").value("Sambalpur"))
                .andExpect(jsonPath("$.results[0].code").value("SBP"));

        mockMvc.perform(get("/api/locations/route")
                        .param("origin", "Sambalpur")
                        .param("transfer", "Delhi")
                        .param("destination", "Jaipur"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.origin.resolved").value(true))
                .andExpect(jsonPath("$.transfer.resolved").value(true))
                .andExpect(jsonPath("$.destination.resolved").value(true))
                .andExpect(jsonPath("$.totalDistanceKm").isNumber());
    }
}
