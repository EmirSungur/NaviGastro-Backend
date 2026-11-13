package com.navigastro.backend.service;

import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.exception.TooManyRequestsException;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Mail bombalamaya karşı: IP başına 10 dk'da 5, restoran başına saatte 60. Sayaçlar veritabanında (RateLimitStore). */
@Component
@RequiredArgsConstructor
public class FeedbackRateLimiter {

    static final int PER_CLIENT_MAX = 5;
    static final Duration PER_CLIENT_WINDOW = Duration.ofMinutes(10);
    static final int PER_RESTAURANT_MAX = 60;
    static final Duration PER_RESTAURANT_WINDOW = Duration.ofHours(1);

    private final RateLimitStore store;

    public void check(String slug, String clientId) {
        take("feedback:c:" + slug + "|" + clientId, PER_CLIENT_MAX, PER_CLIENT_WINDOW);
        take("feedback:r:" + slug, PER_RESTAURANT_MAX, PER_RESTAURANT_WINDOW);
    }

    private void take(String key, int max, Duration window) {
        if (store.hit(key, window) > max) {
            throw new TooManyRequestsException(
                    ErrorCode.FEEDBACK_RATE_LIMITED, "Çok fazla değerlendirme gönderildi, lütfen daha sonra deneyin");
        }
    }
}
