package com.team_monk.backend.port;

import com.team_monk.backend.domain.model.Station;

import java.util.List;

/**
 * Resolves place names and coordinates from an external geocoding service when curated stations do not match.
 */
public interface LocationGeocoder {

    List<Station> search(String query, int limit);
}
