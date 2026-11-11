package com.navigastro.backend.dto;

import org.jspecify.annotations.Nullable;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** qrToken ayarlar henüz kaydedilmediyse null; süper admin menü bağlantısını kopyalarken kullanır. */
public record SuperAdminRestaurantResponse(
        UUID id,
        String slug,
        String name,
        Instant createdAt,
        boolean active,
        @Nullable String qrToken,
        long adminCount,
        long productCount,
        List<UserRef> admins) {}
