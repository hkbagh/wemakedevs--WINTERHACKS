package com.team_monk.backend.adapter.external;

import com.team_monk.backend.dto.LatePassDtos.RouteCoordinate;
import com.team_monk.backend.dto.LatePassDtos.RouteLocationPoint;
import com.team_monk.backend.dto.LatePassDtos.RouteWaypoint;
import com.team_monk.backend.port.RouteGeometryProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Builds realistic multi-point route polylines using OSRM routing with curated rail corridor waypoints
 * and smooth geodesic curve interpolation fallback.
 */
@Component
public class OsrmRouteGeometryProvider implements RouteGeometryProvider {

    private static final Logger log = LoggerFactory.getLogger(OsrmRouteGeometryProvider.class);
    private static final int MAX_CACHE = 300;
    private static final double EARTH_RADIUS_KM = 6371.0;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String osrmBaseUrl;
    private final Map<String, List<RouteWaypoint>> corridors;
    private final Map<String, LegGeometry> cache = Collections.synchronizedMap(
            new LinkedHashMap<>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, LegGeometry> eldest) {
                    return size() > MAX_CACHE;
                }
            }
    );

    @Autowired
    public OsrmRouteGeometryProvider(
            ObjectMapper objectMapper,
            @Value("${app.routing.osrm-base-url:https://router.project-osrm.org/route/v1/driving}") String osrmBaseUrl,
            @Value("${app.routing.timeout-ms:3500}") int timeoutMs
    ) {
        this(buildRestClient(timeoutMs), objectMapper, osrmBaseUrl);
    }

    OsrmRouteGeometryProvider(RestClient restClient, ObjectMapper objectMapper, String osrmBaseUrl) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.osrmBaseUrl = osrmBaseUrl;
        this.corridors = loadCorridors(objectMapper);
    }

    private static RestClient buildRestClient(int timeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeoutMs);
        factory.setReadTimeout(timeoutMs);
        return RestClient.builder().requestFactory(factory).build();
    }

    private static Map<String, List<RouteWaypoint>> loadCorridors(ObjectMapper mapper) {
        try (InputStream is = new ClassPathResource("sample-data/rail-corridors.json").getInputStream()) {
            List<CorridorDef> defs = mapper.readValue(is, new TypeReference<>() {
            });
            Map<String, List<RouteWaypoint>> map = new LinkedHashMap<>();
            for (CorridorDef def : defs) {
                String forwardKey = corridorKey(def.from(), def.to());
                map.put(forwardKey, List.copyOf(def.waypoints()));
                List<RouteWaypoint> reversed = new ArrayList<>(def.waypoints());
                Collections.reverse(reversed);
                map.put(corridorKey(def.to(), def.from()), List.copyOf(reversed));
            }
            return Collections.unmodifiableMap(map);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load sample-data/rail-corridors.json", ex);
        }
    }

    @Override
    public LegGeometry resolveLeg(RouteLocationPoint from, RouteLocationPoint to, String transportMode) {
        if (!from.resolved() || !to.resolved()) {
            return new LegGeometry(List.of(), List.of(), 0.0, "UNRESOLVED");
        }

        String cacheKey = String.format(Locale.ROOT, "%.4f,%.4f->%.4f,%.4f|%s",
                from.lat(), from.lon(), to.lat(), to.lon(), transportMode == null ? "TRAIN" : transportMode);
        LegGeometry cached = cache.get(cacheKey);
        if (cached != null) {
            return cached;
        }

        List<RouteWaypoint> corridorWaypoints = findCorridorWaypoints(from.resolvedName(), to.resolvedName());

        LegGeometry resolved = tryOsrmRoute(from, to, corridorWaypoints);
        if (resolved == null) {
            resolved = buildInterpolatedFallback(from, to, corridorWaypoints);
        }

        cache.put(cacheKey, resolved);
        return resolved;
    }

    private LegGeometry tryOsrmRoute(
            RouteLocationPoint from,
            RouteLocationPoint to,
            List<RouteWaypoint> waypoints
    ) {
        if (osrmBaseUrl == null || osrmBaseUrl.isBlank()) {
            return null;
        }
        try {
            List<RouteCoordinate> anchors = new ArrayList<>();
            anchors.add(new RouteCoordinate(from.lat(), from.lon()));
            for (RouteWaypoint wp : waypoints) {
                anchors.add(new RouteCoordinate(wp.lat(), wp.lon()));
            }
            anchors.add(new RouteCoordinate(to.lat(), to.lon()));

            StringBuilder coordStr = new StringBuilder();
            for (int i = 0; i < anchors.size(); i++) {
                if (i > 0) coordStr.append(';');
                coordStr.append(String.format(Locale.ROOT, "%.5f,%.5f", anchors.get(i).lon(), anchors.get(i).lat()));
            }

            String urlStr = osrmBaseUrl.replaceAll("/$", "")
                    + "/" + coordStr
                    + "?overview=simplified&geometries=geojson";
            String body = restClient.get().uri(URI.create(urlStr)).retrieve().body(String.class);
            if (body == null || body.isBlank()) {
                return null;
            }

            JsonNode root = objectMapper.readTree(body);
            JsonNode routes = root.path("routes");
            if (!routes.isArray() || routes.isEmpty()) {
                return null;
            }

            JsonNode primary = routes.get(0);
            JsonNode coords = primary.path("geometry").path("coordinates");
            if (!coords.isArray() || coords.size() < 2) {
                return null;
            }

            List<RouteCoordinate> path = new ArrayList<>(coords.size());
            for (JsonNode pair : coords) {
                if (pair.isArray() && pair.size() >= 2) {
                    path.add(new RouteCoordinate(pair.get(1).asDouble(), pair.get(0).asDouble()));
                }
            }
            double distKm = round1(primary.path("distance").asDouble(0.0) / 1000.0);
            if (distKm <= 0.0) {
                distKm = round1(pathDistanceKm(path));
            }
            String source = waypoints.isEmpty() ? "OSRM_CORRIDOR" : "OSRM_RAIL_CORRIDOR";
            return new LegGeometry(List.copyOf(path), waypoints, distKm, source);
        } catch (RuntimeException ex) {
            log.debug("OSRM route geometry lookup failed ({} -> {}): {}",
                    from.resolvedName(), to.resolvedName(), ex.getClass().getSimpleName());
            return null;
        }
    }

    private static LegGeometry buildInterpolatedFallback(
            RouteLocationPoint from,
            RouteLocationPoint to,
            List<RouteWaypoint> waypoints
    ) {
        List<RouteCoordinate> anchors = new ArrayList<>();
        anchors.add(new RouteCoordinate(from.lat(), from.lon()));
        for (RouteWaypoint wp : waypoints) {
            anchors.add(new RouteCoordinate(wp.lat(), wp.lon()));
        }
        anchors.add(new RouteCoordinate(to.lat(), to.lon()));

        List<RouteCoordinate> smoothPath = new ArrayList<>();
        for (int i = 0; i < anchors.size() - 1; i++) {
            RouteCoordinate a = anchors.get(i);
            RouteCoordinate b = anchors.get(i + 1);
            int steps = waypoints.isEmpty() ? 14 : 6;
            double midLat = (a.lat() + b.lat()) / 2.0;
            double midLon = (a.lon() + b.lon()) / 2.0;
            double dLat = b.lat() - a.lat();
            double dLon = b.lon() - a.lon();
            // Gentle perpendicular curve offset when no intermediate junctions exist.
            double curveFactor = waypoints.isEmpty() ? 0.08 : 0.03;
            double ctrlLat = midLat - dLon * curveFactor;
            double ctrlLon = midLon + dLat * curveFactor;

            for (int s = 0; s < steps; s++) {
                double t = (double) s / steps;
                double oneMinusT = 1.0 - t;
                double lat = oneMinusT * oneMinusT * a.lat() + 2 * oneMinusT * t * ctrlLat + t * t * b.lat();
                double lon = oneMinusT * oneMinusT * a.lon() + 2 * oneMinusT * t * ctrlLon + t * t * b.lon();
                smoothPath.add(new RouteCoordinate(lat, lon));
            }
        }
        smoothPath.add(anchors.getLast());

        double distKm = round1(pathDistanceKm(smoothPath));
        String source = waypoints.isEmpty() ? "GEODESIC_INTERPOLATED" : "CURATED_RAIL_CORRIDOR";
        return new LegGeometry(List.copyOf(smoothPath), waypoints, distKm, source);
    }

    private List<RouteWaypoint> findCorridorWaypoints(String fromName, String toName) {
        String from = normalizeCity(fromName);
        String to = normalizeCity(toName);
        return corridors.getOrDefault(corridorKey(from, to), List.of());
    }

    private static String corridorKey(String a, String b) {
        return normalizeCity(a) + "->" + normalizeCity(b);
    }

    private static String normalizeCity(String city) {
        if (city == null) return "";
        String norm = city.trim().toLowerCase(Locale.ROOT);
        if ("new delhi".equals(norm)) return "delhi";
        return norm;
    }

    private static double pathDistanceKm(List<RouteCoordinate> path) {
        double total = 0.0;
        for (int i = 0; i < path.size() - 1; i++) {
            total += haversineKm(path.get(i).lat(), path.get(i).lon(), path.get(i + 1).lat(), path.get(i + 1).lon());
        }
        return total;
    }

    private static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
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

    private record CorridorDef(String from, String to, List<RouteWaypoint> waypoints) {
    }
}
