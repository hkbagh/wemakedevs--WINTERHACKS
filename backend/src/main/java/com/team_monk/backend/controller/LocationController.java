package com.team_monk.backend.controller;

import com.team_monk.backend.dto.LatePassDtos.LocationSearchResponse;
import com.team_monk.backend.dto.LatePassDtos.RouteMapResponse;
import com.team_monk.backend.service.LocationSearchService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Provides intelligent location autocomplete and geographic route resolution for journey planning and maps.
 */
@RestController
@RequestMapping("/api/locations")
public class LocationController {

    private final LocationSearchService locationSearchService;

    public LocationController(LocationSearchService locationSearchService) {
        this.locationSearchService = locationSearchService;
    }

    @GetMapping("/search")
    public LocationSearchResponse search(
            @RequestParam(name = "q", defaultValue = "") String query,
            @RequestParam(name = "limit", defaultValue = "8") int limit
    ) {
        return locationSearchService.search(query, limit);
    }

    @GetMapping("/route")
    public RouteMapResponse resolveRoute(
            @RequestParam String origin,
            @RequestParam String transfer,
            @RequestParam String destination,
            @RequestParam(defaultValue = "TRAIN") String firstMode,
            @RequestParam(defaultValue = "BUS") String connectingMode
    ) {
        return locationSearchService.resolveRoute(origin, transfer, destination, firstMode, connectingMode);
    }
}
