package com.latepass.util;

import java.security.SecureRandom;
import java.util.HexFormat;

public final class IdGenerator {
    private static final SecureRandom RANDOM = new SecureRandom();
    private IdGenerator() {}

    private static String hex(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }

    /** Unguessable journey id, e.g. J-3fa91c20be77 (48 bits of randomness). */
    public static String journeyId() { return "J-" + hex(6); }

    /** Unguessable pass id, e.g. LP-8f3a91c2d04b77e1 (64 bits of randomness). */
    public static String passId() { return "LP-" + hex(8); }
}
