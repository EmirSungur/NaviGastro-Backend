package com.navigastro.backend.service;

import java.time.Duration;
import java.time.Instant;

/** QR yenileme kuralının tek kaynağı: restoran başına ayda 1 kez. Frontend bu kuralı kopyalamaz, sonucu backend'den alır. */
public final class QrPolicy {

    public static final Duration COOLDOWN = Duration.ofDays(30);

    private QrPolicy() {}

    /** Bir sonraki yenilemenin izinli olduğu an; hiç yenilenmediyse null (şimdi izinli). */
    public static Instant nextAllowed(Instant lastRegeneratedAt) {
        return lastRegeneratedAt == null ? null : lastRegeneratedAt.plus(COOLDOWN);
    }

    public static boolean canRegenerateNow(Instant lastRegeneratedAt) {
        Instant next = nextAllowed(lastRegeneratedAt);
        return next == null || !next.isAfter(Instant.now());
    }
}
