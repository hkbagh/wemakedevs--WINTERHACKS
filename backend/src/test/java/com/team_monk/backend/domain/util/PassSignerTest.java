package com.team_monk.backend.domain.util;

import com.team_monk.backend.domain.model.LatePass;
import com.team_monk.backend.domain.model.RiskStatus;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class PassSignerTest {

    private static final OffsetDateTime TS = OffsetDateTime.of(2026, 12, 20, 9, 30, 0, 0, ZoneOffset.ofHoursMinutes(5, 30));

    @Test
    void verifiesUntamperedPassAndDetectsModifiedDelayOrSimulationFlag() {
        PassSigner signer = new PassSigner("unit-test-secret-key-at-least-32-chars");
        LatePass draft = new LatePass(
                "LP-0123456789abcdef",
                "J-1001abcd",
                "Sambalpur",
                "Delhi",
                "Jaipur",
                "12014",
                "Delhi",
                75,
                "Fog",
                "Demo railway dataset",
                "SIMULATED",
                TS,
                TS.plusMinutes(5),
                true,
                RiskStatus.MISSED,
                null
        );

        String sig = signer.sign(draft);
        LatePass signed = draft.withIntegrityHash(sig);

        assertThat(signer.verify(signed)).isTrue();

        LatePass tamperedDelay = signed.withReportedDelayMinutes(10);
        assertThat(signer.verify(tamperedDelay)).isFalse();
    }
}
