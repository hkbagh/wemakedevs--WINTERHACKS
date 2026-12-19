package com.team_monk.backend.port;

import com.team_monk.backend.domain.model.AlternativeOption;

import java.util.List;

public interface AlternativeCatalog {
    List<AlternativeOption> findRoute(String fromCity, String toCity);
}
