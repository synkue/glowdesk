package com.glowdesk.common.util;

import java.security.SecureRandom;

public final class NoGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private NoGenerator() {
    }

    public static String next(String prefix) {
        StringBuilder sb = new StringBuilder(prefix);
        sb.append(TimeUtils.compact(TimeUtils.now()));
        for (int i = 0; i < 6; i++) {
            sb.append(CHARS.charAt(RANDOM.nextInt(CHARS.length())));
        }
        return sb.toString();
    }

    public static String code(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(CHARS.charAt(RANDOM.nextInt(CHARS.length())));
        }
        return sb.toString();
    }
}
