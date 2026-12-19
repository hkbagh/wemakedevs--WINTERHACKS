package com.team_monk.backend.domain.model;

/**
 * Sample train running-delay profile used in demonstration and fallback modes.
 */
public record TrainScheduleSample(
        String number,
        String name,
        int normalDelayMinutes,
        int fogDelayMinutes
) {
}
