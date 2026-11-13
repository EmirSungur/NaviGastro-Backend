package com.navigastro.backend.service;

import com.navigastro.backend.config.AppLimits;
import com.navigastro.backend.entity.PasswordResetToken;
import com.navigastro.backend.entity.User;
import com.navigastro.backend.exception.BadRequestException;
import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.exception.TooManyRequestsException;
import com.navigastro.backend.repository.PasswordResetTokenRepository;
import com.navigastro.backend.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * "Şifremi unuttum": e-postaya tek kullanımlık, kısa ömürlü bir bağlantı gönderir. Hesabın var olup olmadığı hiçbir
 * yanıttan anlaşılamaz. Ham token saklanmaz (yalnızca SHA-256 özeti); şifre değişince eski oturumlar da geçersiz olur.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PasswordResetService {

    static final Duration TOKEN_TTL = Duration.ofMinutes(30);
    static final int PER_IP_MAX = 10;
    static final int PER_EMAIL_MAX = 3;
    private static final Duration LIMIT_WINDOW = Duration.ofHours(1);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final RateLimitStore rateLimits;
    private final LoginAttemptService loginAttempts;
    private final MailService mailService;
    private final AppLimits limits;

    @Value("${navigastro.frontend-url}")
    private String frontendUrl;

    /** Her durumda sessizce döner (hesap yok, pasif, sınır aşıldı...); yalnızca IP sınırı aşılırsa 429 verir. */
    @Transactional
    public void request(String email, String clientIp) {
        if (rateLimits.hit("reset:ip:" + clientIp, LIMIT_WINDOW) > PER_IP_MAX) {
            throw new TooManyRequestsException(ErrorCode.TOO_MANY_LOGIN_ATTEMPTS, "Çok fazla istek, lütfen daha sonra deneyin");
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (rateLimits.hit("reset:email:" + normalized, LIMIT_WINDOW) > PER_EMAIL_MAX) {
            return;
        }
        User user = userRepository.findByEmail(normalized).filter(User::isActive).orElse(null);
        if (user == null) {
            return;
        }

        String raw = newToken();
        tokenRepository.deleteByUserId(user.getId());
        PasswordResetToken token = new PasswordResetToken();
        token.setUserId(user.getId());
        token.setTokenHash(sha256(raw));
        token.setExpiresAt(Instant.now().plus(TOKEN_TTL));
        tokenRepository.save(token);

        String link = frontendUrl + "/admin/reset-password?token=" + raw;
        String body = "Merhaba,\n\nNaviGastro hesabınız için bir şifre sıfırlama isteği aldık. Yeni şifrenizi "
                + TOKEN_TTL.toMinutes() + " dakika içinde şu bağlantıdan belirleyebilirsiniz:\n\n" + link
                + "\n\nBu isteği siz yapmadıysanız bu e-postayı yok sayın; şifreniz değişmez.\n";
        try {
            mailService.send(user.getEmail(), "NaviGastro şifre sıfırlama", body);
        } catch (RuntimeException e) {
            // Gönderim hatası yanıttan hesabın varlığını sızdırmasın; hata zaten MailService'te loglandı.
            log.warn("Şifre sıfırlama e-postası gönderilemedi");
        }
    }

    @Transactional
    public void reset(String rawToken, String newPassword) {
        if (newPassword.length() < limits.passwordMinLength()) {
            throw new BadRequestException(
                    ErrorCode.PASSWORD_TOO_SHORT,
                    "Şifre en az " + limits.passwordMinLength() + " karakter olmalı",
                    java.util.Map.of("min", limits.passwordMinLength()));
        }
        PasswordResetToken token = tokenRepository
                .findByTokenHash(sha256(rawToken))
                .filter(t -> t.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new BadRequestException(ErrorCode.PASSWORD_RESET_INVALID, "Bağlantı geçersiz ya da süresi dolmuş"));
        User user = userRepository
                .findById(token.getUserId())
                .filter(User::isActive)
                .orElseThrow(() -> new BadRequestException(ErrorCode.PASSWORD_RESET_INVALID, "Bağlantı geçersiz ya da süresi dolmuş"));

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        // Saniyeye yuvarlanır: JWT'nin "iat" değeri saniye hassasiyetindedir, yeni oturum yanlışlıkla geçersiz sayılmasın.
        user.setPasswordChangedAt(Instant.now().truncatedTo(ChronoUnit.SECONDS));
        userRepository.save(user);
        tokenRepository.deleteByUserId(user.getId());

        loginAttempts.recordSuccess(user.getEmail());
        if (user.getUsername() != null) {
            loginAttempts.recordSuccess(user.getUsername());
        }
    }

    /** Süresi dolmuş bağlantıları siler. */
    @Transactional
    public int purgeExpired() {
        return tokenRepository.deleteExpiredBefore(Instant.now());
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
