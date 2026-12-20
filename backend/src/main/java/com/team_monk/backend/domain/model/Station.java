package com.team_monk.backend.domain.model;

import java.util.List;

/**
 * Geographic coordinates and metadata for a supported city or railway station.
 */
public record Station(
        String name,
        double lat,
        double lon,
        String code,
        String state,
        List<String> aliases
) {
    public Station {
        aliases = aliases == null ? List.of() : List.copyOf(aliases);
    }

    public Station(String name, double lat, double lon) {
        this(name, lat, lon, null, null, List.of());
    }
}
