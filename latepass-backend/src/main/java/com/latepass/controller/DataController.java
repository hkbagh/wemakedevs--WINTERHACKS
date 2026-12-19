package com.latepass.controller;

import com.latepass.dto.Dtos.TrainStatus;
import com.latepass.dto.Dtos.WeatherInfo;
import com.latepass.exception.ApiException;
import com.latepass.service.TrainStatusService;
import com.latepass.service.WeatherService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class DataController {
    private final TrainStatusService trains;
    private final WeatherService weather;

    public DataController(TrainStatusService trains, WeatherService weather) {
        this.trains = trains;
        this.weather = weather;
    }

    @GetMapping("/trains/{number}/status")
    public TrainStatus trainStatus(@PathVariable String number) { return trains.getStatus(number); }

    @GetMapping("/weather")
    public WeatherInfo weather(@RequestParam(required = false) String location,
                               @RequestParam(required = false) Double lat,
                               @RequestParam(required = false) Double lon) {
        boolean hasCoords = lat != null && lon != null;
        if ((location == null || location.isBlank()) && !hasCoords) {
            throw ApiException.badRequest("Provide 'location' (e.g. Delhi) or both 'lat' and 'lon'.");
        }
        return weather.get(location, lat, lon);
    }
}
