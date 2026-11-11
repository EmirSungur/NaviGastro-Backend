package com.navigastro.backend.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * Şifre denemelerine karşı basit, bellek içi koruma: aynı kullanıcı kimliği için
 * art arda {@value #MAX_FAILURES} hatalı denemeden sonra {@value #LOCK_MINUTES} dakika kilitler.
 * Tek sunuculu kurulum için yeterlidir; çok sunuculu ortamda paylaşılan bir depoya taşınmalı.
 */
@Service
public class LoginAttemptService {

    static final int MAX_FAILURES = 5;
    static final long LOCK_MINUTES = 15;

    private record Entry(int failures, Instant lockedUntil) {}

    private final ConcurrentHashMap<String, Entry> entries = new ConcurrentHashMap<>();

    private static String key(String identifier) {
        return identifier.trim().toLowerCase(Locale.ROOT);
    }

    public boolean isLocked(String identifier) {
        Entry e = entries.get(key(identifier));
        return e != null && e.lockedUntil() != null && e.lockedUntil().isAfter(Instant.now());
    }

    public void recordFailure(String identifier) {
        entries.merge(key(identifier), new Entry(1, null), (old, ignored) -> {
            boolean expired = old.lockedUntil() != null && !old.lockedUntil().isAfter(Instant.now());
            int failures = expired ? 1 : old.failures() + 1;
            Instant lock = failures >= MAX_FAILURES ? Instant.now().plus(Duration.ofMinutes(LOCK_MINUTES)) : null;
            return new Entry(failures, lock);
        });
    }

    public void recordSuccess(String identifier) {
        entries.remove(key(identifier));
    }
}
