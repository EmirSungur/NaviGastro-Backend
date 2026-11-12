package com.navigastro.backend.service;

import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.exception.TooManyRequestsException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Herkese açık değerlendirme ucunun kötüye kullanımını (mail bombalama) sınırlar. Değerlendirmeler veritabanında
 * tutulmadığı için sayaçlar bellektedir; tek sunuculu kurulum için yeterlidir (bkz. LoginAttemptService).
 * İki sınır: aynı kişi (IP) için 10 dakikada en çok 5, bir restoran için saatte en çok 60 değerlendirme.
 */
@Component
public class FeedbackRateLimiter {

    static final int PER_CLIENT_MAX = 5;
    static final Duration PER_CLIENT_WINDOW = Duration.ofMinutes(10);
    static final int PER_RESTAURANT_MAX = 60;
    static final Duration PER_RESTAURANT_WINDOW = Duration.ofHours(1);
    private static final int MAX_KEYS = 20_000;

    private final ConcurrentHashMap<String, Deque<Instant>> hits = new ConcurrentHashMap<>();

    /** Sınır aşılmadıysa bu denemeyi sayar; aşıldıysa TooManyRequestsException fırlatır. */
    public void check(String slug, String clientId) {
        if (hits.size() > MAX_KEYS) {
            hits.clear(); // bellek sınırı: saldırı altında sayaçları sıfırlamak, belleği şişirmekten iyidir
        }
        Instant now = Instant.now();
        take("c:" + slug + "|" + clientId, PER_CLIENT_MAX, PER_CLIENT_WINDOW, now);
        take("r:" + slug, PER_RESTAURANT_MAX, PER_RESTAURANT_WINDOW, now);
    }

    private void take(String key, int max, Duration window, Instant now) {
        Deque<Instant> deque = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (deque) {
            Instant cutoff = now.minus(window);
            while (!deque.isEmpty() && deque.peekFirst().isBefore(cutoff)) {
                deque.pollFirst();
            }
            if (deque.size() >= max) {
                throw new TooManyRequestsException(
                        ErrorCode.FEEDBACK_RATE_LIMITED, "Çok fazla değerlendirme gönderildi, lütfen daha sonra deneyin");
            }
            deque.addLast(now);
        }
    }
}
