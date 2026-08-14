package com.navigastro.backend.dto;

import com.navigastro.backend.entity.UserRole;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Süper admin panelindeki kullanıcı satırı. Şifre hash'i bilerek dışarı verilmez. */
public record SuperAdminUserResponse(
        UUID id,
        String email,
        String username,
        UserRole role,
        Instant createdAt,
        List<RestaurantSummary> restaurants) {}
