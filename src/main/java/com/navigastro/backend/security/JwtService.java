package com.navigastro.backend.security;

import com.navigastro.backend.entity.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private static final String ROLE_CLAIM = "role";

    private final SecretKey key;
    private final long expirationMinutes;

    public JwtService(
            @Value("${navigastro.jwt.secret}") String secret,
            @Value("${navigastro.jwt.expiration-minutes}") long expirationMinutes) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMinutes = expirationMinutes;
    }

    public long expirationSeconds() {
        return expirationMinutes * 60;
    }

    public String generateToken(UUID userId, UserRole role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(userId.toString())
                .claim(ROLE_CLAIM, role.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expirationMinutes, ChronoUnit.MINUTES)))
                .signWith(key)
                .compact();
    }

    private static final String PURPOSE_CLAIM = "purpose";
    private static final String TWO_FACTOR_PURPOSE = "2fa";
    private static final long CHALLENGE_MINUTES = 5;

    /** Parola doğrulandı, 2. adım bekleniyor: kısa ömürlü, yalnızca /api/auth/login/2fa'da kabul edilen anahtar. */
    public String generateTwoFactorChallenge(UUID userId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(userId.toString())
                .claim(PURPOSE_CLAIM, TWO_FACTOR_PURPOSE)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(CHALLENGE_MINUTES, ChronoUnit.MINUTES)))
                .signWith(key)
                .compact();
    }

    /** Geçersiz/süresi dolmuş ya da oturum anahtarı olan token için JwtException/IllegalArgumentException fırlatır. */
    public UUID parseTwoFactorChallenge(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        if (!TWO_FACTOR_PURPOSE.equals(claims.get(PURPOSE_CLAIM, String.class))) {
            throw new IllegalArgumentException("2FA doğrulama anahtarı değil");
        }
        return UUID.fromString(claims.getSubject());
    }

    public AuthenticatedUser parse(String token) {
        Claims claims =
                Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();

        // 2FA doğrulama anahtarı oturum olarak kabul edilmez
        if (claims.get(PURPOSE_CLAIM) != null) {
            throw new IllegalArgumentException("Oturum anahtarı değil");
        }
        UUID userId = UUID.fromString(claims.getSubject());
        // Rol talebi olmayan eski token: en dar yetki (restoran yöneticisi).
        UserRole role = UserRole.RESTAURANT_ADMIN;
        String raw = claims.get(ROLE_CLAIM, String.class);
        if (raw != null) {
            try {
                role = UserRole.valueOf(raw);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return new AuthenticatedUser(userId, role, claims.getIssuedAt().toInstant());
    }

    public record AuthenticatedUser(UUID id, UserRole role, Instant issuedAt) {}
}
