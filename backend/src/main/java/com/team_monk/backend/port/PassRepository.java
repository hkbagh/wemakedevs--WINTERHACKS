package com.team_monk.backend.port;

import com.team_monk.backend.domain.model.LatePass;

import java.util.Optional;

public interface PassRepository {
    LatePass save(LatePass pass);

    Optional<LatePass> findById(String passId);
}
