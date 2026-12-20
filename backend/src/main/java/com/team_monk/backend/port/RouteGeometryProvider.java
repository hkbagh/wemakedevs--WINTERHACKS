package com.team_monk.backend.port;

import com.team_monk.backend.dto.LatePassDtos.RouteCoordinate;
import com.team_monk.backend.dto.LatePassDtos.RouteLocationPoint;
import com.team_monk.backend.dto.LatePassDtos.RouteWaypoint;

import java.util.List;

/**
 * Resolves multi-point route geometry and route distance between two geographic locations.
 */
public interface RouteGeometryProvider {

    LegGeometry resolveLeg(RouteLocationPoint from, RouteLocationPoint to, String transportMode);

    record LegGeometry(
            List<RouteCoordinate> path,
            List<RouteWaypoint> waypoints,
            double distanceKm,
            String source
    ) {
    }
}
