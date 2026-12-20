package com.team_monk.backend.service;

import com.team_monk.backend.adapter.external.JsonStationDirectory;
import com.team_monk.backend.domain.model.Station;
import com.team_monk.backend.dto.LatePassDtos.LocationSearchResponse;
import com.team_monk.backend.dto.LatePassDtos.RouteMapResponse;
import com.team_monk.backend.port.LocationGeocoder;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LocationSearchServiceTest {

    private final JsonStationDirectory directory = new JsonStationDirectory(new ObjectMapper());

    @Test
    void ranksStationCodesAliasesAndFuzzyTyposFirst() {
        LocationGeocoder unusedGeocoder = (q, limit) -> List.of();
        LocationSearchService service = new LocationSearchService(directory, unusedGeocoder);

        LocationSearchResponse byCode = service.search("NDLS", 5);
        assertThat(byCode.results()).isNotEmpty();
        assertThat(byCode.results().getFirst().name()).isEqualTo("New Delhi");

        LocationSearchResponse byAlias = service.search("Bombay", 5);
        assertThat(byAlias.results()).isNotEmpty();
        assertThat(byAlias.results().getFirst().name()).isEqualTo("Mumbai");

        LocationSearchResponse byTypo = service.search("Jaipr", 5);
        assertThat(byTypo.results()).isNotEmpty();
        assertThat(byTypo.results().getFirst().name()).isEqualTo("Jaipur");
    }

    @Test
    void augmentsWithGeocoderForUnknownCitiesAndComputesRouteDistances() {
        LocationGeocoder stubGeocoder = (q, limit) -> {
            if ("Darbhanga".equalsIgnoreCase(q)) {
                return List.of(new Station("Darbhanga", 26.15, 85.89, null, "Bihar", List.of()));
            }
            if ("Bihar Sharif".equalsIgnoreCase(q)) {
                return List.of(new Station("Bihar Sharif", 25.20, 85.52, null, "Bihar", List.of()));
            }
            return List.of();
        };
        LocationSearchService service = new LocationSearchService(directory, stubGeocoder);

        LocationSearchResponse search = service.search("Darbhanga", 5);
        assertThat(search.results()).hasSize(1);
        assertThat(search.results().getFirst().source()).isEqualTo("OPEN_METEO_GEOCODING");
        assertThat(search.results().getFirst().state()).isEqualTo("Bihar");

        assertThat(service.resolvePoint("Bihar Sharif").resolvedName()).isEqualTo("Bihar Sharif");
        assertThat(service.resolvePoint("Bihar Sharif").source()).isEqualTo("OPEN_METEO_GEOCODING");

        RouteMapResponse route = service.resolveRoute("Sambalpur", "Delhi", "Jaipur");
        assertThat(route.origin().resolved()).isTrue();
        assertThat(route.transfer().resolved()).isTrue();
        assertThat(route.destination().resolved()).isTrue();
        assertThat(route.firstLegDistanceKm()).isGreaterThan(900.0);
        assertThat(route.connectingLegDistanceKm()).isBetween(200.0, 300.0);
        assertThat(route.totalDistanceKm()).isEqualTo(
                Math.round((route.firstLegDistanceKm() + route.connectingLegDistanceKm()) * 10.0) / 10.0
        );
    }
}
