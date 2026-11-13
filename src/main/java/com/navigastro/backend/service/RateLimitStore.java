package com.navigastro.backend.service;

import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sabit pencereli sayaçlar (veritabanında): hız sınırı ve giriş kilidi bunu kullanır.
 * Her işlem kendi işleminde (REQUIRES_NEW) çalışır: çağıran işlem hata yüzünden geri alınsa bile sayaç korunur
 * (ör. yanlış şifre istisnası giriş işlemini geri alır, hatalı deneme yine de sayılmalıdır).
 */
@Component
@RequiredArgsConstructor
public class RateLimitStore {

    private final JdbcTemplate jdbc;

    /** Sayacı bir artırır (pencere dolduysa 1'den başlatır) ve yeni değeri döner. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int hit(String key, Duration window) {
        double seconds = window.toMillis() / 1000.0;
        Integer hits = jdbc.queryForObject(
                """
                insert into rate_limits (key, hits, window_start) values (?, 1, now())
                on conflict (key) do update set
                  hits = case when rate_limits.window_start < now() - make_interval(secs => ?) then 1 else rate_limits.hits + 1 end,
                  window_start = case when rate_limits.window_start < now() - make_interval(secs => ?) then now() else rate_limits.window_start end
                returning hits
                """,
                Integer.class,
                key,
                seconds,
                seconds);
        return hits == null ? 1 : hits;
    }

    /** Aktif penceredeki sayaç (yoksa ya da pencere dolduysa 0). */
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public int count(String key, Duration window) {
        Integer hits = jdbc.query(
                "select hits from rate_limits where key = ? and window_start >= now() - make_interval(secs => ?)",
                rs -> rs.next() ? rs.getInt(1) : 0,
                key,
                window.toMillis() / 1000.0);
        return hits == null ? 0 : hits;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void reset(String key) {
        jdbc.update("delete from rate_limits where key = ?", key);
    }

    /** Süresi çoktan dolmuş sayaçları siler. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int purgeOlderThan(Duration age) {
        return jdbc.update("delete from rate_limits where window_start < now() - make_interval(secs => ?)", age.toMillis() / 1000.0);
    }
}
