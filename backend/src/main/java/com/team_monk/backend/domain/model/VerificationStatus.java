package com.team_monk.backend.domain.model;

/**
 * Outcome returned by the public Late Pass verification flow.
 */
public enum VerificationStatus {
    VERIFIED_BY_LATE_PASS,
    INVALID,
    INTEGRITY_CHECK_FAILED,
    SOURCE_UNAVAILABLE
}
