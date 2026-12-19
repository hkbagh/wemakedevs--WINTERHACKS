package com.latepass.controller;

import com.latepass.dto.Dtos.FogRequest;
import com.latepass.dto.Dtos.FogStatus;
import com.latepass.service.SimulationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/simulation/fog")
public class SimulationController {
    private final SimulationService simulation;

    public SimulationController(SimulationService simulation) { this.simulation = simulation; }

    @GetMapping
    public FogStatus status() { return simulation.status(); }

    @PostMapping
    public FogStatus set(@Valid @RequestBody FogRequest request) {
        return simulation.set(request.enabled(), request.visibilityMeters(), request.delayMinutes());
    }
}
