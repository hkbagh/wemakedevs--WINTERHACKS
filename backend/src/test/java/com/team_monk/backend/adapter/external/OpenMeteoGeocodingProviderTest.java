package com.team_monk.backend.adapter.external;

import com.team_monk.backend.domain.model.Station;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OpenMeteoGeocodingProviderTest {

    @Test
    void encodesMultiWordCityWithoutDoubleEncodingAndCachesResults() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ObjectMapper mapper = new ObjectMapper();

        String body = """
                {
                  "results": [
                    {
                      "name": "Bihār Sharīf",
                      "latitude": 25.20084,
                      "longitude": 85.52389,
                      "admin1": "Bihar"
                    }
                  ]
                }
                """;

        server.expect(requestTo("https://geocoding-api.open-meteo.com/v1/search?name=Bihar%20Sharif&count=5&language=en&format=json&countryCode=IN"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        OpenMeteoGeocodingProvider provider = new OpenMeteoGeocodingProvider(
                builder.build(),
                mapper,
                "https://geocoding-api.open-meteo.com/v1/search"
        );

        List<Station> first = provider.search("Bihar Sharif", 5);
        List<Station> second = provider.search("Bihar Sharif", 5);

        assertThat(first).hasSize(1);
        assertThat(first.getFirst().name()).isEqualTo("Bihār Sharīf");
        assertThat(first.getFirst().state()).isEqualTo("Bihar");
        assertThat(second).hasSize(1);
        server.verify();
    }
}
