package com.team_monk.backend.port;

import com.team_monk.backend.domain.model.WeatherSnapshot;

public interface WeatherProvider {
    WeatherSnapshot getWeather(String location, Double latitude, Double longitude);
}
