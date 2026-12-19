package com.team_monk.backend.domain.model;

/**
 * Freshness classification of the latest travel or weather observation.
 */
public enum DataFreshness {
    FRESH,
    AGING,
    STALE,
    MISSING
}
