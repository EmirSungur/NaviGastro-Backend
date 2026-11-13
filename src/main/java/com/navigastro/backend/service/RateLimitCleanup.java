package com.navigastro.backend.service;

import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Süresi dolmuş hız sınırı sayaçlarını saatte bir temizler (tablo şişmesin). */
@Component
@RequiredArgsConstructor
@Slf4j
public class RateLimitCleanup {

    private final RateLimitStore store;

    @Scheduled(initialDelayString = "PT10M", fixedDelayString = "PT1H")
    public void purge() {
        int removed = store.purgeOlderThan(Duration.ofDays(1));
        if (removed > 0) {
            log.info("Süresi dolan {} hız sınırı kaydı silindi", removed);
        }
    }
}
