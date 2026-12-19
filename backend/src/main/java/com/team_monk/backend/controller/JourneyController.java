package com.team_monk.backend.controller;

import com.team_monk.backend.domain.model.Journey;
import com.team_monk.backend.dto.LatePassDtos.AlternativesResponse;
import com.team_monk.backend.dto.LatePassDtos.CreateJourneyRequest;
import com.team_monk.backend.dto.LatePassDtos.JourneyHistoryResponse;
import com.team_monk.backend.dto.LatePassDtos.JourneyResponse;
import com.team_monk.backend.dto.LatePassDtos.RiskResponse;
import com.team_monk.backend.service.AlternativeService;
import com.team_monk.backend.service.JourneyService;
import com.team_monk.backend.service.RiskAssessmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for creating journeys, calculating connection risk, retrieving alternatives, and reading history.
 */
@RestController
@RequestMapping("/api/journeys")
public class JourneyController {

    private final JourneyService journeyService;
    private final RiskAssessmentService riskAssessmentService;
    private final AlternativeService alternativeService;

    public JourneyController(
            JourneyService journeyService,
            RiskAssessmentService riskAssessmentService,
            AlternativeService alternativeService
    ) {
        this.journeyService = journeyService;
        this.riskAssessmentService = riskAssessmentService;
        this.alternativeService = alternativeService;
    }

    @PostMapping
    public ResponseEntity<JourneyResponse> create(@Valid @RequestBody CreateJourneyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(journeyService.create(request));
    }

    @GetMapping("/{id}")
    public JourneyResponse get(@PathVariable String id) {
        return journeyService.get(id);
    }

    @GetMapping("/{id}/risk")
    public RiskResponse risk(@PathVariable String id) {
        Journey journey = journeyService.getEntity(id);
        return riskAssessmentService.assess(journey);
    }

    @GetMapping("/{id}/alternatives")
    public AlternativesResponse alternatives(@PathVariable String id) {
        return alternativeService.findAlternatives(id);
    }

    @GetMapping("/{id}/history")
    public JourneyHistoryResponse history(@PathVariable String id) {
        return journeyService.history(id);
    }
}
