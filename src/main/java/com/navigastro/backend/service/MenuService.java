package com.navigastro.backend.service;

import com.navigastro.backend.dto.PublicMenuResponse;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Herkese açık menü. Okuma yükü yazmadan çok fazla olduğu için restoran başına menü verisi kısa süre
 * (navigastro.menu-cache-ttl-seconds) bellekte tutulur; süre dolunca bir sonraki istek yeniler. Böylece değişiklikler
 * çok sunuculu kurulumda da en geç bu süre içinde yansır. 0 verilirse önbellek kapalıdır.
 * QR jetonu önbellekten bağımsız olarak her istekte doğrulanır.
 */
@Service
public class MenuService {

    private record Entry(MenuSnapshotLoader.Snapshot snapshot, long loadedAtNanos) {}

    private static final int LOCK_STRIPES = 16;

    private final MenuSnapshotLoader loader;
    private final long ttlNanos;
    /** Yalnızca var olan restoranlar girer (anahtar sayısı restoran sayısıyla sınırlı). */
    private final Map<String, Entry> cache = new ConcurrentHashMap<>();
    /**
     * Yenileme sırasında aynı restoran için tek veritabanı okuması yapılır. synchronized/compute yerine ReentrantLock:
     * sanal thread'ler veritabanını beklerken taşıyıcı thread'i kilitlemez. Sabit sayıda kilit, rastgele adreslerle şişmez.
     */
    private final ReentrantLock[] locks = new ReentrantLock[LOCK_STRIPES];

    public MenuService(
            MenuSnapshotLoader loader, @Value("${navigastro.menu-cache-ttl-seconds:10}") long ttlSeconds) {
        this.loader = loader;
        this.ttlNanos = Math.max(0, ttlSeconds) * 1_000_000_000L;
        for (int i = 0; i < LOCK_STRIPES; i++) {
            locks[i] = new ReentrantLock();
        }
    }

    public PublicMenuResponse getPublicMenu(String slug, String token) {
        Optional<MenuSnapshotLoader.Snapshot> found = snapshot(slug);
        if (found.isEmpty()) {
            return PublicMenuResponse.failure("not_found");
        }
        MenuSnapshotLoader.Snapshot snapshot = found.get();
        if (!snapshot.active()) {
            return PublicMenuResponse.failure("inactive");
        }
        if (snapshot.qrToken() != null && !snapshot.qrToken().equals(token)) {
            return PublicMenuResponse.failure("invalid_token");
        }
        return snapshot.menu();
    }

    private Optional<MenuSnapshotLoader.Snapshot> snapshot(String slug) {
        if (ttlNanos == 0) {
            return loader.load(slug);
        }
        Entry cached = fresh(slug);
        if (cached != null) {
            return Optional.of(cached.snapshot());
        }
        ReentrantLock lock = locks[Math.floorMod(slug.hashCode(), LOCK_STRIPES)];
        lock.lock();
        try {
            // Kilidi beklerken başka istek yenilemiş olabilir.
            cached = fresh(slug);
            if (cached != null) {
                return Optional.of(cached.snapshot());
            }
            Optional<MenuSnapshotLoader.Snapshot> loaded = loader.load(slug);
            if (loaded.isPresent()) {
                cache.put(slug, new Entry(loaded.get(), System.nanoTime()));
            } else {
                cache.remove(slug);
            }
            return loaded;
        } finally {
            lock.unlock();
        }
    }

    private Entry fresh(String slug) {
        Entry entry = cache.get(slug);
        return entry != null && System.nanoTime() - entry.loadedAtNanos() < ttlNanos ? entry : null;
    }
}
