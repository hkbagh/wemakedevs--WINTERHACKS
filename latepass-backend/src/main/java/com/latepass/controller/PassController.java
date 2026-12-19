package com.latepass.controller;

import com.latepass.dto.Dtos.CreatePassRequest;
import com.latepass.dto.Dtos.PassResponse;
import com.latepass.dto.Dtos.VerifyResponse;
import com.latepass.service.PassService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/passes")
public class PassController {
    private final PassService service;

    public PassController(PassService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PassResponse create(@Valid @RequestBody CreatePassRequest request) { return service.create(request); }

    /** Public endpoint used by the QR verification page. Always 200; the outcome is in verificationStatus. */
    @GetMapping("/verify/{passId}")
    public VerifyResponse verify(@PathVariable String passId) { return service.verify(passId); }
}
