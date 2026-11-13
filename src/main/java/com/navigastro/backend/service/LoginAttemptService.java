package com.navigastro.backend.service;

import java.time.Duration;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Şifre denemelerine karşı koruma: aynı kullanıcı kimliği için {@value #MAX_FAILURES} hatalı denemeden sonra pencere
 * ({@value #LOCK_MINUTES} dk) dolana kadar kilitler. Sayaç veritabanındadır (yeniden başlatmada ve çok sunucuda korunur).
 */
@Service
@RequiredArgsConstructor
public class LoginAttemptService {

    static final int MAX_FAILURES = 5;
    static final long LOCK_MINUTES = 15;
    private static final Duration WINDOW = Duration.ofMinutes(LOCK_MINUTES);

    private final RateLimitStore store;

    private static String key(String identifier) {
        return "login:" + identifier.trim().toLowerCase(Locale.ROOT);
    }

    public boolean isLocked(String identifier) {
        return store.count(key(identifier), WINDOW) >= MAX_FAILURES;
    }

    public void recordFailure(String identifier) {
        store.hit(key(identifier), WINDOW);
    }

    public void recordSuccess(String identifier) {
        store.reset(key(identifier));
    }
}
