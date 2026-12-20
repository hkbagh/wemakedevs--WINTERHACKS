package com.team_monk.backend.adapter.external;

import com.team_monk.backend.dto.LatePassDtos.RouteLocationPoint;
import com.team_monk.backend.port.RouteGeometryProvider.LegGeometry;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OsrmRouteGeometryProviderTest {

    private static final RouteLocationPoint SAMBALPUR = new RouteLocationPoint(
            "Sambalpur", "Sambalpur", "SBP", "Odisha", 21.47, 83.97, true, "STATION_DIRECTORY"
    );
    private static final RouteLocationPoint DELHI = new RouteLocationPoint(
            "Delhi", "Delhi", "DLI", "Delhi", 28.64, 77.21, true, "STATION_DIRECTORY"
    );

    @Test
    void usesOsrmGeometryAndCuratedCorridorWaypointsWhenAvailable() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ObjectMapper mapper = new ObjectMapper();

        String body = """
                {
                  "routes": [
                    {
                      "distance": 1245600.0,
                      "geometry": {
                        "coordinates": [
                          [83.97, 21.47],
                          [82.15, 22.06],
                          [78.55, 25.44],
                          [77.21, 28.64]
                        ]
                      }
                    }
                  ]
                }
                """;

        server.expect(requestTo(org.hamcrest.Matchers.containsString("overview=simplified&geometries=geojson")))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        OsrmRouteGeometryProvider provider = new OsrmRouteGeometryProvider(
                builder.build(), mapper, "https://router.project-osrm.org/route/v1/driving"
        );

        LegGeometry leg = provider.resolveLeg(SAMBALPUR, DELHI, "TRAIN");

        assertThat(leg.source()).isEqualTo("OSRM_RAIL_CORRIDOR");
        assertThat(leg.path()).hasSize(4);
        assertThat(leg.waypoints()).isNotEmpty();
        assertThat(leg.distanceKm()).isEqualTo(1245.6);
        server.verify();
    }

    @Test
    void fallsBackToMultiPointCorridorInterpolationWhenOsrmErrors() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ObjectMapper mapper = new ObjectMapper();

        server.expect(requestTo(org.hamcrest.Matchers.containsString("router.project-osrm.org")))
                .andRespond(withServerError());

        OsrmRouteGeometryProvider provider = new OsrmRouteGeometryProvider(
                builder.build(), mapper, "https://router.project-osrm.org/route/v1/driving"
        );

        LegGeometry leg = provider.resolveLeg(SAMBALPUR, DELHI, "TRAIN");

        assertThat(leg.source()).isEqualTo("CURATED_RAIL_CORRIDOR");
        assertThat(leg.path().size()).isGreaterThan(15);
        assertThat(leg.waypoints()).extracting(w -> w.name()).contains("Bilaspur", "Jhansi");
        server.verify();
    }
}
