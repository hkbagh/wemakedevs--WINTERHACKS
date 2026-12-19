package com.latepass.controller;

import com.latepass.dto.Dtos.AlternativesResponse;
import com.latepass.dto.Dtos.CreateJourneyRequest;
import com.latepass.dto.Dtos.RiskResponse;
import com.latepass.model.Journey;
import com.latepass.model.JourneyUpdate;
import com.latepass.service.JourneyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/journeys")
public class JourneyController {
    private final JourneyService service;

    public JourneyController(JourneyService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Journey create(@Valid @RequestBody CreateJourneyRequest request) { return service.create(request); }

    @GetMapping("/{id}")
    public Journey get(@PathVariable String id) { return service.get(id); }

    /** Recalculates the connection risk now (and records history / fires an alert on a state change). */
    @GetMapping("/{id}/risk")
    public RiskResponse risk(@PathVariable String id) { return service.evaluateAndRecord(id); }

    @GetMapping("/{id}/alternatives")
    public AlternativesResponse alternatives(@PathVariable String id) { return service.alternatives(id); }

    @GetMapping("/{id}/history")
    public List<JourneyUpdate> history(@PathVariable String id) { return service.history(id); }
}
