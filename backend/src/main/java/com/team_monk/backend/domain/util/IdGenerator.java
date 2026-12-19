package com.team_monk.backend.domain.util;

import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * Generates unguessable cryptographic identifiers for journeys and Late Pass records.
 */
public final class IdGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    private IdGenerator() {
    }

    public static String journeyId() {
        byte[] bytes = new byte[4];
        RANDOM.nextBytes(bytes);
        return "J-" + HEX.formatHex(bytes);
    }

    public static String passId() {
        byte[] bytes = new byte[8];
        RANDOM.nextBytes(bytes);
        return "LP-" + HEX.formatHex(bytes);
    }

    public static String randomHexSecret(int byteLength) {
        byte[] bytes = new byte[byteLength];
        RANDOM.nextBytes(bytes);
        return HEX.formatHex(bytes);
    }
}
