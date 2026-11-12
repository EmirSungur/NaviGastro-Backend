package com.navigastro.backend.dto;

import com.navigastro.backend.entity.UserRole;
import java.util.UUID;

/** expiresInSeconds: frontend oturum çerezi süresini buna göre ayarlar. */
public record LoginResponse(String token, UUID userId, String email, UserRole role, long expiresInSeconds) {}
