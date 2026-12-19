package com.team_monk.backend.domain.util;

import com.team_monk.backend.domain.model.LatePass;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;

/**
 * Signs and verifies Late Pass records using length-prefixed canonical serialization and HMAC-SHA256.
 */
public class PassSigner {

    private static final String ALGORITHM = "HmacSHA256";
    private final byte[] secretBytes;

    public PassSigner(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("Pass signing secret must not be blank");
        }
        this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String sign(LatePass pass) {
        String canonical = canonicalForm(pass);
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secretBytes, ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Unable to compute HMAC-SHA256 signature", ex);
        }
    }

    public boolean verify(LatePass pass) {
        if (pass == null || pass.integrityHash() == null || pass.integrityHash().isBlank()) {
            return false;
        }
        byte[] expected = sign(pass).getBytes(StandardCharsets.UTF_8);
        byte[] actual = pass.integrityHash().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, actual);
    }

    private String canonicalForm(LatePass p) {
        String[] parts = {
                p.passId(),
                p.journeyId(),
                p.origin(),
                p.transferStation(),
                p.destination(),
                p.serviceNumber(),
                p.station(),
                String.valueOf(p.reportedDelayMinutes()),
                p.reportedReason(),
                p.source(),
                p.sourceType(),
                instant(p.sourceUpdatedAt()),
                instant(p.generatedAt()),
                String.valueOf(p.simulation()),
                String.valueOf(p.riskStatus())
        };
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            String value = part == null ? "" : part;
            sb.append(value.length()).append(':').append(value).append(';');
        }
        return sb.toString();
    }

    private static String instant(OffsetDateTime timestamp) {
        return timestamp == null ? "" : timestamp.toInstant().truncatedTo(ChronoUnit.MILLIS).toString();
    }
}
