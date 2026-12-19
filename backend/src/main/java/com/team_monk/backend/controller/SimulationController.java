package com.team_monk.backend.controller;

import com.team_monk.backend.dto.LatePassDtos.FogSimulationRequest;
import com.team_monk.backend.dto.LatePassDtos.FogSimulationResponse;
import com.team_monk.backend.service.SimulationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controlled heavy-fog simulation endpoint feeding simulated parameters through the risk engine.
 */
@RestController
@RequestMapping("/api/simulation")
public class SimulationController {

    private final SimulationService simulationService;

    public SimulationController(SimulationService simulationService) {
        this.simulationService = simulationService;
    }

    @PostMapping("/fog")
    public FogSimulationResponse fog(@Valid @RequestBody FogSimulationRequest request) {
        return simulationService.setFogSimulation(request);
    }
}
