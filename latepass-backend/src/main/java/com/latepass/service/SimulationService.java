package com.latepass.service;

import com.latepass.config.AppProperties;
import com.latepass.dto.Dtos.FogStatus;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Holds the demo fog switch. It only supplies *inputs* (delay, visibility); the normal RiskEngine does the
 * calculation, exactly as plan section 11 requires. State is per instance - run one instance for the demo.
 */
@Service
public class SimulationService {
    private record State(boolean enabled, int visibilityMeters, Integer delayOverride, OffsetDateTime updatedAt) {}

    private final AppProperties props;
    private final Clock clock;
    private final AtomicReference<State> state;

    public SimulationService(AppProperties props, Clock clock) {
        this.props = props;
        this.clock = clock;
        this.state = new AtomicReference<>(new State(false, props.fog().visibilityMeters(), null, OffsetDateTime.now(clock)));
    }

    public FogStatus set(boolean enabled, Integer visibilityMeters, Integer delayMinutes) {
        int vis = visibilityMeters != null ? visibilityMeters : props.fog().visibilityMeters();
        state.set(new State(enabled, vis, enabled ? delayMinutes : null, OffsetDateTime.now(clock)));
        return status();
    }

    public FogStatus status() {
        State s = state.get();
        return new FogStatus(s.enabled(), s.visibilityMeters(), s.delayOverride(), props.fog().delayMinutes(), s.updatedAt(),
                s.enabled() ? "SIMULATION - heavy fog scenario is ON (demonstration data, not a real weather reading)"
                            : "Simulation off");
    }

    public boolean isEnabled() { return state.get().enabled(); }
    public int visibilityMeters() { return state.get().visibilityMeters(); }
    public Integer delayOverride() { return state.get().delayOverride(); }
}
