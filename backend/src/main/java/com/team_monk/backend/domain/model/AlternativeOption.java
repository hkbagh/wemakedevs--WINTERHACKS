package com.team_monk.backend.domain.model;

/**
 * Alternative transport schedule entry loaded from sample or provider datasets.
 */
public record AlternativeOption(
        String id,
        TransportType type,
        String name,
        String serviceNumber,
        String fromCity,
        String toCity,
        String departure,
        String arrival
) {
}
