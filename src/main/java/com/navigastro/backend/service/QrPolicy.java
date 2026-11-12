package com.navigastro.backend.service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;

/** QR yenileme kuralının tek kaynağı: restoran başına ayda 1 kez. Frontend bu kuralı kopyalamaz, sonucu backend'den alır. */
public final class QrPolicy {

    public static final Duration COOLDOWN = Duration.ofDays(30);

    /** Okunması kolay, birbirine benzeyen karakterler (0/o, 1/l/i) çıkarılmış alfabe. */
    private static final String TOKEN_ALPHABET = "23456789abcdefghjkmnpqrstuvwxyz";

    /** QR adresindeki token uzunluğu: kısa adres = daha sade, daha kolay taranan QR kodu. */
    public static final int TOKEN_LENGTH = 8;

    private static final SecureRandom RANDOM = new SecureRandom();

    private QrPolicy() {}

    /**
     * Yeni QR token'ı. Bu bir güvenlik sırrı değil, eski basılı kodları geçersiz kılan bir sürüm numarasıdır; bu yüzden
     * kısa tutulur (31^8, yaklaşık 850 milyar olasılık, tahmin edilemeyecek kadar çok). Eski (uzun) token'lar çalışmaya devam eder.
     */
    public static String newToken() {
        StringBuilder sb = new StringBuilder(TOKEN_LENGTH);
        for (int i = 0; i < TOKEN_LENGTH; i++) {
            sb.append(TOKEN_ALPHABET.charAt(RANDOM.nextInt(TOKEN_ALPHABET.length())));
        }
        return sb.toString();
    }

    /** Bir sonraki yenilemenin izinli olduğu an; hiç yenilenmediyse null (şimdi izinli). */
    public static Instant nextAllowed(Instant lastRegeneratedAt) {
        return lastRegeneratedAt == null ? null : lastRegeneratedAt.plus(COOLDOWN);
    }

    public static boolean canRegenerateNow(Instant lastRegeneratedAt) {
        Instant next = nextAllowed(lastRegeneratedAt);
        return next == null || !next.isAfter(Instant.now());
    }
}
