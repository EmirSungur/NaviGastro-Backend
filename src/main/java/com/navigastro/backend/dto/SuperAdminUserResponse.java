package com.navigastro.backend.dto;

import org.jspecify.annotations.Nullable;
import com.navigastro.backend.entity.UserRole;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Süper admin panelindeki kullanıcı satırı. Şifre hash'i bilerek dışarı verilmez.
 * defaultPassword: hesap hâlâ migration'la gelen, herkesin bildiği şifreyi kullanıyor.
 */
public record SuperAdminUserResponse(
        UUID id,
        String email,
        @Nullable String username,
        UserRole role,
        boolean active,
        Instant createdAt,
        @Nullable Instant lastLoginAt,
        boolean defaultPassword,
        List<RestaurantSummary> restaurants) {}
