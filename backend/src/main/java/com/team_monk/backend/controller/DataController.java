package com.team_monk.backend.controller;

import com.team_monk.backend.domain.model.TrainStatusSnapshot;
import com.team_monk.backend.domain.model.WeatherSnapshot;
import com.team_monk.backend.dto.LatePassDtos.TrainStatusResponse;
import com.team_monk.backend.dto.LatePassDtos.WeatherResponse;
import com.team_monk.backend.exception.ApiException;
import com.team_monk.backend.port.TrainStatusProvider;
import com.team_monk.backend.port.WeatherProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints exposing train running status and weather/visibility lookups with source attribution.
 */
@RestController
@RequestMapping("/api")
public class DataController {

    private final TrainStatusProvider trainStatusProvider;
    private final WeatherProvider weatherProvider;

    public DataController(TrainStatusProvider trainStatusProvider, WeatherProvider weatherProvider) {
        this.trainStatusProvider = trainStatusProvider;
        this.weatherProvider = weatherProvider;
    }

    @GetMapping("/trains/{number}/status")
    public TrainStatusResponse trainStatus(@PathVariable String number) {
        TrainStatusSnapshot s = trainStatusProvider.getStatus(number);
        return new TrainStatusResponse(
                s.serviceNumber(),
                s.serviceName(),
                s.available(),
                s.delayMinutes(),
                s.reason(),
                s.source(),
                s.sourceType(),
                s.simulated(),
                s.updatedAt()
        );
    }

    @GetMapping("/weather")
    public WeatherResponse weather(
            @RequestParam(required = false) String location,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lon
    ) {
        boolean hasCoords = lat != null && lon != null;
        if ((location == null || location.isBlank()) && !hasCoords) {
            throw ApiException.badRequest("Provide 'location' (e.g. Delhi) or both 'lat' and 'lon'.");
        }
        WeatherSnapshot w = weatherProvider.getWeather(location, lat, lon);
        return new WeatherResponse(
                w.location(),
                w.latitude(),
                w.longitude(),
                w.available(),
                w.visibilityMeters(),
                w.temperatureC(),
                w.relativeHumidityPct(),
                w.weatherCode(),
                w.observationType(),
                w.source(),
                w.updatedAt(),
                w.simulated()
        );
    }
}
