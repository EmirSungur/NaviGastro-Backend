package com.navigastro.backend.dto;

import org.jspecify.annotations.Nullable;
import com.navigastro.backend.entity.UserRole;
import java.util.UUID;

/**
 * expiresInSeconds: frontend oturum çerezi süresini buna göre ayarlar.
 * 2FA açık hesapta parola doğrulanınca token/userId/email/role boş döner; twoFactorRequired=true ve challenge ile
 * ikinci adım (POST /api/auth/login/2fa) tamamlanır.
 */
public record LoginResponse(
        @Nullable String token,
        @Nullable UUID userId,
        @Nullable String email,
        @Nullable UserRole role,
        long expiresInSeconds,
        boolean twoFactorRequired,
        @Nullable String challenge) {

    public static LoginResponse session(String token, UUID userId, String email, UserRole role, long expiresInSeconds) {
        return new LoginResponse(token, userId, email, role, expiresInSeconds, false, null);
    }

    public static LoginResponse challenge(String challenge) {
        return new LoginResponse(null, null, null, null, 0, true, challenge);
    }
}
