package com.team_monk.backend.service;

import com.team_monk.backend.adapter.external.JsonStationDirectory;
import com.team_monk.backend.domain.model.Station;
import com.team_monk.backend.dto.LatePassDtos.LocationSearchResponse;
import com.team_monk.backend.dto.LatePassDtos.LocationSuggestion;
import com.team_monk.backend.dto.LatePassDtos.RouteCoordinate;
import com.team_monk.backend.dto.LatePassDtos.RouteLocationPoint;
import com.team_monk.backend.dto.LatePassDtos.RouteMapResponse;
import com.team_monk.backend.dto.LatePassDtos.RouteWaypoint;
import com.team_monk.backend.port.LocationGeocoder;
import com.team_monk.backend.port.RouteGeometryProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Intelligent location search combining curated Indian railway hubs, Open-Meteo geocoding, and route geometry.
 */
@Service
public class LocationSearchService {

    private static final double EARTH_RADIUS_KM = 6371.0;

    private final JsonStationDirectory stationDirectory;
    private final LocationGeocoder geocoder;
    private final RouteGeometryProvider routeGeometryProvider;

    @Autowired
    public LocationSearchService(
            JsonStationDirectory stationDirectory,
            LocationGeocoder geocoder,
            RouteGeometryProvider routeGeometryProvider
    ) {
        this.stationDirectory = stationDirectory;
        this.geocoder = geocoder;
        this.routeGeometryProvider = routeGeometryProvider;
    }

    public LocationSearchService(JsonStationDirectory stationDirectory, LocationGeocoder geocoder) {
        this(stationDirectory, geocoder, defaultGeometryFallback());
    }

    private static RouteGeometryProvider defaultGeometryFallback() {
        return (from, to, mode) -> {
            if (!from.resolved() || !to.resolved()) {
                return new RouteGeometryProvider.LegGeometry(List.of(), List.of(), 0.0, "UNRESOLVED");
            }
            double dist = Math.round(haversineKm(from.lat(), from.lon(), to.lat(), to.lon()) * 10.0) / 10.0;
            return new RouteGeometryProvider.LegGeometry(
                    List.of(new RouteCoordinate(from.lat(), from.lon()), new RouteCoordinate(to.lat(), to.lon())),
                    List.of(),
                    dist,
                    "HAVERSINE"
            );
        };
    }

    public LocationSearchResponse search(String query, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 12));
        String cleaned = query == null ? "" : query.trim();

        List<Station> localMatches = stationDirectory.search(cleaned, safeLimit);
        List<LocationSuggestion> combined = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();

        for (Station s : localMatches) {
            seenKeys.add(dedupKey(s));
            combined.add(new LocationSuggestion(s.name(), s.code(), s.state(), s.lat(), s.lon(), "STATION_DIRECTORY"));
        }

        if (cleaned.length() >= 3 && combined.size() < Math.min(safeLimit, 5)) {
            List<Station> geocoded = geocoder.search(cleaned, safeLimit);
            for (Station g : geocoded) {
                if (combined.size() >= safeLimit) {
                    break;
                }
                if (seenKeys.add(dedupKey(g))) {
                    combined.add(new LocationSuggestion(g.name(), null, g.state(), g.lat(), g.lon(), "OPEN_METEO_GEOCODING"));
                }
            }
        }

        return new LocationSearchResponse(cleaned, List.copyOf(combined));
    }

    public RouteMapResponse resolveRoute(String origin, String transfer, String destination) {
        return resolveRoute(origin, transfer, destination, "TRAIN", "BUS");
    }

    public RouteMapResponse resolveRoute(
            String origin,
            String transfer,
            String destination,
            String firstMode,
            String connectingMode
    ) {
        RouteLocationPoint originPt = resolvePoint(origin);
        RouteLocationPoint transferPt = resolvePoint(transfer);
        RouteLocationPoint destPt = resolvePoint(destination);

        RouteGeometryProvider.LegGeometry leg1 = routeGeometryProvider.resolveLeg(originPt, transferPt, firstMode);
        RouteGeometryProvider.LegGeometry leg2 = routeGeometryProvider.resolveLeg(transferPt, destPt, connectingMode);

        Double firstLegKm = originPt.resolved() && transferPt.resolved() ? leg1.distanceKm() : null;
        Double connectingLegKm = transferPt.resolved() && destPt.resolved() ? leg2.distanceKm() : null;
        Double totalKm = firstLegKm != null && connectingLegKm != null
                ? round1(firstLegKm + connectingLegKm)
                : null;

        List<RouteWaypoint> allWaypoints = new ArrayList<>(leg1.waypoints());
        allWaypoints.addAll(leg2.waypoints());

        String geometrySource = leg1.source().equals(leg2.source())
                ? leg1.source()
                : leg1.source() + "+" + leg2.source();

        return new RouteMapResponse(
                originPt,
                transferPt,
                destPt,
                firstLegKm,
                connectingLegKm,
                totalKm,
                leg1.path(),
                leg2.path(),
                List.copyOf(allWaypoints),
                geometrySource
        );
    }

    public RouteLocationPoint resolvePoint(String rawLabel) {
        String label = rawLabel == null ? "" : rawLabel.trim();
        if (label.isEmpty()) {
            return new RouteLocationPoint("", "", null, null, 0.0, 0.0, false, "UNRESOLVED");
        }

        Optional<Station> exact = stationDirectory.find(label);
        if (exact.isPresent()) {
            Station s = exact.get();
            return new RouteLocationPoint(label, s.name(), s.code(), s.state(), s.lat(), s.lon(), true, "STATION_DIRECTORY");
        }

        List<Station> remote = geocoder.search(label, 1);
        if (!remote.isEmpty()) {
            Station g = remote.getFirst();
            return new RouteLocationPoint(label, g.name(), null, g.state(), g.lat(), g.lon(), true, "OPEN_METEO_GEOCODING");
        }

        return new RouteLocationPoint(label, label, null, null, 0.0, 0.0, false, "UNRESOLVED");
    }

    public static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return EARTH_RADIUS_KM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private static String dedupKey(Station s) {
        String state = s.state() == null ? "" : s.state().trim().toLowerCase(Locale.ROOT);
        return s.name().trim().toLowerCase(Locale.ROOT) + "|" + state;
    }
}
