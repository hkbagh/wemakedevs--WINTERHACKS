package com.team_monk.backend.adapter.external;

import com.team_monk.backend.config.AppProperties;
import com.team_monk.backend.domain.model.TrainStatusSnapshot;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class SampleTrainStatusProviderTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-12-20T04:00:00Z"),
            ZoneOffset.ofHoursMinutes(5, 30)
    );

    private static AppProperties props(String liveUrl, String apiKey) {
        return new AppProperties(
                new AppProperties.Storage("memory"),
                new AppProperties.Cors(List.of()),
                new AppProperties.Risk(30, 10, 30),
                new AppProperties.Simulation(45, 75),
                new AppProperties.Weather("https://api.open-meteo.com/v1/forecast", 2000, "Asia/Kolkata"),
                new AppProperties.Railway(liveUrl, apiKey, 2000),
                new AppProperties.Pass("http://localhost:5173", "secret", false),
                new AppProperties.RateLimit(60, 1000),
                new AppProperties.Monitor(""),
                new AppProperties.Aws("ap-south-1", null, null)
        );
    }

    @Test
    void parsesRailCoreLiveEnvelopeWithDateAndHeaders() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ObjectMapper mapper = new ObjectMapper();

        String body = """
                {
                  "success": true,
                  "data": {
                    "train_number": "12951",
                    "train_name": "Rajdhani Express",
                    "status": "RUNNING",
                    "status_text": "Running 23 minutes late",
                    "delay_minutes": 23,
                    "current_station_name": "Kota Junction"
                  },
                  "meta": {
                    "freshness": {
                      "live_feed_age_seconds": 45
                    }
                  }
                }
                """;

        server.expect(requestTo("https://ir.railcore.tech/v1/trains/12951/live?date=2026-12-20"))
                .andExpect(header("X-RailCore-Key", "rk_live_test_key"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        SampleTrainStatusProvider provider = new SampleTrainStatusProvider(
                mapper,
                props("https://ir.railcore.tech/v1/trains/{number}/live?date={date}", "rk_live_test_key"),
                builder.build(),
                FIXED_CLOCK
        );

        TrainStatusSnapshot snapshot = provider.getStatus("12951");

        assertThat(snapshot.available()).isTrue();
        assertThat(snapshot.serviceName()).isEqualTo("Rajdhani Express");
        assertThat(snapshot.delayMinutes()).isEqualTo(23);
        assertThat(snapshot.source()).isEqualTo("RailCore Live API");
        assertThat(snapshot.sourceType()).isEqualTo("LIVE");
        assertThat(snapshot.reason()).contains("Running 23 minutes late").contains("Kota Junction");
        assertThat(snapshot.updatedAt()).isEqualTo(Instant.parse("2026-12-20T03:59:15Z").atOffset(ZoneOffset.ofHoursMinutes(5, 30)));
        server.verify();
    }

    @Test
    void fallsBackToSampleDatasetWhenRailCoreErrors() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ObjectMapper mapper = new ObjectMapper();

        server.expect(requestTo("https://ir.railcore.tech/v1/trains/12014/live?date=2026-12-20"))
                .andRespond(withServerError());

        SampleTrainStatusProvider provider = new SampleTrainStatusProvider(
                mapper,
                props("https://ir.railcore.tech/v1/trains/{number}/live?date={date}", "rk_live_test_key"),
                builder.build(),
                FIXED_CLOCK
        );

        TrainStatusSnapshot snapshot = provider.getStatus("12014");

        assertThat(snapshot.available()).isTrue();
        assertThat(snapshot.sourceType()).isEqualTo("SAMPLE");
        assertThat(snapshot.source()).isEqualTo("Demo railway dataset");
        server.verify();
    }
}
