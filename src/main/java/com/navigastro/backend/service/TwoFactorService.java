package com.navigastro.backend.service;

import com.navigastro.backend.dto.RecoveryCodesResponse;
import com.navigastro.backend.dto.TwoFactorSetupResponse;
import com.navigastro.backend.dto.TwoFactorStatusResponse;
import com.navigastro.backend.entity.User;
import com.navigastro.backend.exception.BadRequestException;
import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.exception.NotFoundException;
import com.navigastro.backend.exception.TooManyRequestsException;
import com.navigastro.backend.repository.UserRepository;
import com.navigastro.backend.security.Totp;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** İki aşamalı doğrulama (TOTP): kurulum, açma/kapama, giriş doğrulaması ve tek kullanımlık kurtarma kodları. */
@Service
@RequiredArgsConstructor
public class TwoFactorService {

    private static final String ISSUER = "NaviGastro";
    private static final int RECOVERY_CODE_COUNT = 8;
    private static final String RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TotpCrypto crypto;
    private final LoginAttemptService attempts;

    private User load(UUID userId) {
        return userRepository
                .findById(userId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.USER_NOT_FOUND, "Kullanıcı bulunamadı"));
    }

    @Transactional(readOnly = true)
    public TwoFactorStatusResponse status(UUID userId) {
        User user = load(userId);
        return new TwoFactorStatusResponse(user.isTotpEnabled(), user.isTotpEnabled() ? user.getTotpRecoveryCodes().size() : 0);
    }

    /** Yeni anahtar üretir; kod ile onaylanana kadar 2FA etkin olmaz. Açıkken yeniden kurulum yapılamaz (önce kapatılmalı). */
    @Transactional
    public TwoFactorSetupResponse setup(UUID userId) {
        User user = load(userId);
        if (user.isTotpEnabled()) {
            throw new BadRequestException(ErrorCode.TWO_FACTOR_ALREADY_ENABLED, "İki aşamalı doğrulama zaten açık");
        }
        String secret = Totp.generateSecret();
        user.setTotpSecret(crypto.encrypt(secret));
        userRepository.save(user);
        String label = URLEncoder.encode(ISSUER + ":" + user.getEmail(), StandardCharsets.UTF_8).replace("+", "%20");
        String url = "otpauth://totp/" + label + "?secret=" + secret + "&issuer=" + ISSUER + "&algorithm=SHA1&digits=6&period=30";
        return new TwoFactorSetupResponse(secret, url);
    }

    /** Uygulamadaki ilk kodu doğrular, 2FA'yı açar ve kurtarma kodlarını (yalnızca bir kez gösterilir) döndürür. */
    @Transactional
    public RecoveryCodesResponse enable(UUID userId, String code) {
        User user = load(userId);
        if (user.isTotpEnabled()) {
            throw new BadRequestException(ErrorCode.TWO_FACTOR_ALREADY_ENABLED, "İki aşamalı doğrulama zaten açık");
        }
        if (user.getTotpSecret() == null) {
            throw new BadRequestException(ErrorCode.TWO_FACTOR_NOT_SETUP, "Önce kurulumu başlatın");
        }
        guardAttempts(userId);
        long step = Totp.verify(crypto.decrypt(user.getTotpSecret()), code, Instant.now());
        if (step < 0) {
            attempts.recordFailure(attemptKey(userId));
            throw new BadRequestException(ErrorCode.TWO_FACTOR_INVALID, "Doğrulama kodu hatalı");
        }
        attempts.recordSuccess(attemptKey(userId));
        List<String> plain = newRecoveryCodes();
        user.setTotpRecoveryCodes(plain.stream().map(TwoFactorService::hash).collect(java.util.stream.Collectors.toCollection(ArrayList::new)));
        user.setTotpLastStep(step);
        user.setTotpEnabled(true);
        userRepository.save(user);
        return new RecoveryCodesResponse(plain);
    }

    /** Kapatmak için hem parola hem de geçerli bir kod (ya da kurtarma kodu) gerekir. */
    @Transactional
    public void disable(UUID userId, String password, String code) {
        User user = load(userId);
        if (!user.isTotpEnabled()) return;
        guardAttempts(userId);
        if (!passwordEncoder.matches(password, user.getPasswordHash()) || !consumeCode(user, code)) {
            attempts.recordFailure(attemptKey(userId));
            throw new BadRequestException(ErrorCode.TWO_FACTOR_INVALID, "Parola ya da doğrulama kodu hatalı");
        }
        attempts.recordSuccess(attemptKey(userId));
        clear(user);
        userRepository.save(user);
    }

    /** Süper admin: telefonunu ve kurtarma kodlarını kaybeden kullanıcının 2FA'sını sıfırlar. */
    @Transactional
    public void reset(UUID userId) {
        User user = load(userId);
        clear(user);
        userRepository.save(user);
    }

    /** Giriş ikinci adımı: kod doğruysa true (tek kullanımlık kurtarma kodu da kabul edilir). */
    @Transactional
    public boolean verifyLogin(User user, String code) {
        guardAttempts(user.getId());
        boolean ok = consumeCode(user, code);
        if (ok) {
            attempts.recordSuccess(attemptKey(user.getId()));
            userRepository.save(user);
        } else {
            attempts.recordFailure(attemptKey(user.getId()));
        }
        return ok;
    }

    private boolean consumeCode(User user, String code) {
        if (code == null || user.getTotpSecret() == null) return false;
        String trimmed = code.trim();
        long step = Totp.verify(crypto.decrypt(user.getTotpSecret()), trimmed, Instant.now());
        // Aynı (ya da daha eski) adımdaki kod ikinci kez kullanılamaz
        if (step >= 0 && (user.getTotpLastStep() == null || step > user.getTotpLastStep())) {
            user.setTotpLastStep(step);
            return true;
        }
        String digest = hash(trimmed);
        List<String> remaining = new ArrayList<>(user.getTotpRecoveryCodes());
        if (remaining.remove(digest)) {
            user.setTotpRecoveryCodes(remaining);
            return true;
        }
        return false;
    }

    private void clear(User user) {
        user.setTotpEnabled(false);
        user.setTotpSecret(null);
        user.setTotpRecoveryCodes(new ArrayList<>());
        user.setTotpLastStep(null);
    }

    private void guardAttempts(UUID userId) {
        if (attempts.isLocked(attemptKey(userId))) {
            throw new TooManyRequestsException(ErrorCode.TOO_MANY_LOGIN_ATTEMPTS, "Çok fazla hatalı deneme. Lütfen daha sonra tekrar deneyin.");
        }
    }

    private static String attemptKey(UUID userId) {
        return "2fa:" + userId;
    }

    private static List<String> newRecoveryCodes() {
        List<String> codes = new ArrayList<>();
        for (int i = 0; i < RECOVERY_CODE_COUNT; i++) {
            StringBuilder sb = new StringBuilder();
            for (int j = 0; j < 10; j++) {
                if (j == 5) sb.append('-');
                sb.append(RECOVERY_ALPHABET.charAt(RANDOM.nextInt(RECOVERY_ALPHABET.length())));
            }
            codes.add(sb.toString());
        }
        return codes;
    }

    private static String hash(String code) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(code.trim().toUpperCase().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
