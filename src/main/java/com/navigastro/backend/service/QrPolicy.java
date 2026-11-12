package com.navigastro.backend.service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;

/** QR yenileme kuralı: restoran başına ayda 1; frontend sonucu backend'den alır. */
public final class QrPolicy {

    public static final Duration COOLDOWN = Duration.ofDays(30);

    private static final String TOKEN_ALPHABET = "23456789abcdefghjkmnpqrstuvwxyz";

    public static final int TOKEN_LENGTH = 8;

    private static final SecureRandom RANDOM = new SecureRandom();

    private QrPolicy() {}

    /** Yeni QR token'ı: güvenlik sırrı değil, eski basılı kodları geçersiz kılan sürüm numarası; kısa tutulur, eski uzun token'lar çalışır. */
    public static String newToken() {
        StringBuilder sb = new StringBuilder(TOKEN_LENGTH);
        for (int i = 0; i < TOKEN_LENGTH; i++) {
            sb.append(TOKEN_ALPHABET.charAt(RANDOM.nextInt(TOKEN_ALPHABET.length())));
        }
        return sb.toString();
    }

    public static Instant nextAllowed(Instant lastRegeneratedAt) {
        return lastRegeneratedAt == null ? null : lastRegeneratedAt.plus(COOLDOWN);
    }

    public static boolean canRegenerateNow(Instant lastRegeneratedAt) {
        Instant next = nextAllowed(lastRegeneratedAt);
        return next == null || !next.isAfter(Instant.now());
    }
}
