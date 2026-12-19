package com.latepass.repository;

import com.latepass.model.LatePass;

import java.util.Optional;

public interface PassRepository {
    void save(LatePass pass);
    Optional<LatePass> findById(String passId);
}
