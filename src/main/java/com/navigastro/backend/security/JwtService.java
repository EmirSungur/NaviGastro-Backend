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

/** JWT üretimi/doğrulaması — domain mantığı değil, bu yüzden `service` değil `security` paketinde. */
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

    /** Token'ı doğrular ve içindeki kullanıcı kimliği + rolü döner. */
    public AuthenticatedUser parse(String token) {
        Claims claims =
                Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();

        UUID userId = UUID.fromString(claims.getSubject());
        // Rol talebi eklenmeden önce üretilmiş token'lar için güvenli varsayılan:
        // en dar yetki olan restoran yöneticiliği.
        UserRole role = UserRole.RESTAURANT_ADMIN;
        String raw = claims.get(ROLE_CLAIM, String.class);
        if (raw != null) {
            try {
                role = UserRole.valueOf(raw);
            } catch (IllegalArgumentException ignored) {
                // Tanınmayan rol adı — varsayılanla devam et.
            }
        }
        return new AuthenticatedUser(userId, role);
    }

    public record AuthenticatedUser(UUID id, UserRole role) {}
}
