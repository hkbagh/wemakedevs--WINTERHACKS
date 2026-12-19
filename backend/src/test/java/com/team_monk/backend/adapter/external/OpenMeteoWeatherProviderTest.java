package com.team_monk.backend.adapter.external;

import com.team_monk.backend.config.AppProperties;
import com.team_monk.backend.domain.model.WeatherSnapshot;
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
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OpenMeteoWeatherProviderTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-12-20T04:00:00Z"),
            ZoneOffset.ofHoursMinutes(5, 30)
    );

    private static AppProperties props() {
        return new AppProperties(
                new AppProperties.Storage("memory"),
                new AppProperties.Cors(List.of()),
                new AppProperties.Risk(30, 10, 30),
                new AppProperties.Simulation(45, 75),
                new AppProperties.Weather("https://api.open-meteo.com/v1/forecast", 2000, "Asia/Kolkata"),
                new AppProperties.Railway("", "", 2000),
                new AppProperties.Pass("http://localhost:5173", "secret", false),
                new AppProperties.RateLimit(60, 1000),
                new AppProperties.Monitor(""),
                new AppProperties.Aws("ap-south-1", null, null)
        );
    }

    @Test
    void parsesOpenMeteoHourlyResponseAndLabelsForecastModelSource() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ObjectMapper mapper = new ObjectMapper();
        JsonStationDirectory stations = new JsonStationDirectory(mapper);

        String body = """
                {
                  "hourly": {
                    "time": ["2026-12-20T09:00", "2026-12-20T10:00"],
                    "visibility": [1200.0, 450.0],
                    "temperature_2m": [11.5, 12.0],
                    "relative_humidity_2m": [94, 92],
                    "weather_code": [45, 45]
                  }
                }
                """;
        server.expect(requestTo(org.hamcrest.Matchers.containsString("latitude=28.64")))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        OpenMeteoWeatherProvider provider = new OpenMeteoWeatherProvider(
                builder.build(), mapper, stations, props(), FIXED_CLOCK
        );

        WeatherSnapshot snapshot = provider.getWeather("Delhi", null, null);

        assertThat(snapshot.available()).isTrue();
        assertThat(snapshot.simulated()).isFalse();
        assertThat(snapshot.visibilityMeters()).isEqualTo(1200);
        assertThat(snapshot.temperatureC()).isEqualTo(11.5);
        assertThat(snapshot.relativeHumidityPct()).isEqualTo(94);
        assertThat(snapshot.source()).contains("Open-Meteo");
        assertThat(snapshot.observationType()).contains("Forecast/model");
        server.verify();
    }

    @Test
    void fallsBackGracefullyWhenOpenMeteoReturnsServerError() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ObjectMapper mapper = new ObjectMapper();
        JsonStationDirectory stations = new JsonStationDirectory(mapper);

        server.expect(requestTo(org.hamcrest.Matchers.containsString("api.open-meteo.com")))
                .andRespond(withServerError());

        OpenMeteoWeatherProvider provider = new OpenMeteoWeatherProvider(
                builder.build(), mapper, stations, props(), FIXED_CLOCK
        );

        WeatherSnapshot snapshot = provider.getWeather("Delhi", null, null);

        assertThat(snapshot.available()).isFalse();
        assertThat(snapshot.visibilityMeters()).isNull();
        assertThat(snapshot.source()).contains("unavailable");
        server.verify();
    }
}
