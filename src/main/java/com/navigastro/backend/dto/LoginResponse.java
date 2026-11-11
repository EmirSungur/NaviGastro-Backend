package com.navigastro.backend.dto;

import com.navigastro.backend.entity.UserRole;
import java.util.UUID;

/**
 * role, frontend'in girişten sonra hangi panele yönlendireceğini bilmesi için döner.
 * expiresInSeconds: token ömrü; frontend oturum çerezinin süresini buna göre ayarlar (kendi sabiti yok).
 */
public record LoginResponse(String token, UUID userId, String email, UserRole role, long expiresInSeconds) {}
