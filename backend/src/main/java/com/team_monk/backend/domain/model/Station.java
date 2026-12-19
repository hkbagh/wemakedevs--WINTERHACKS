package com.team_monk.backend.domain.model;

/**
 * Geographic coordinates for a supported city or railway station.
 */
public record Station(String name, double lat, double lon) {
}
