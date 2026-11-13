package com.navigastro.backend.dto;

import org.jspecify.annotations.Nullable;
import com.navigastro.backend.entity.UserRole;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Şifre hash'i dışarı verilmez. defaultPassword: hesap hâlâ seed şifresini kullanıyor. */
public record SuperAdminUserResponse(
        UUID id,
        String email,
        @Nullable String username,
        UserRole role,
        boolean active,
        Instant createdAt,
        @Nullable Instant lastLoginAt,
        boolean defaultPassword,
        boolean twoFactorEnabled,
        List<RestaurantSummary> restaurants) {}
