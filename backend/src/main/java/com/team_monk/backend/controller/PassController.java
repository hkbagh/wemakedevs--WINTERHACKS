package com.team_monk.backend.controller;

import com.team_monk.backend.dto.LatePassDtos.CreatePassRequest;
import com.team_monk.backend.dto.LatePassDtos.PassResponse;
import com.team_monk.backend.dto.LatePassDtos.VerifyPassResponse;
import com.team_monk.backend.service.PassService;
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
 * Endpoints for generating Late Passes and publicly verifying pass integrity.
 */
@RestController
@RequestMapping("/api/passes")
public class PassController {

    private final PassService passService;

    public PassController(PassService passService) {
        this.passService = passService;
    }

    @PostMapping
    public ResponseEntity<PassResponse> create(@Valid @RequestBody CreatePassRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(passService.create(request));
    }

    @GetMapping("/verify/{passId}")
    public VerifyPassResponse verify(@PathVariable String passId) {
        return passService.verify(passId);
    }
}
