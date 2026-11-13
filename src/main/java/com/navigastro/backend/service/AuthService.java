package com.navigastro.backend.service;

import com.navigastro.backend.exception.UnauthorizedException;
import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.dto.LoginRequest;
import com.navigastro.backend.dto.LoginResponse;
import com.navigastro.backend.entity.User;
import com.navigastro.backend.exception.TooManyRequestsException;
import com.navigastro.backend.repository.UserRepository;
import com.navigastro.backend.security.JwtService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Kullanıcı adı bulunamasa da aynı genel hata döner (kullanıcı keşfini azaltır). */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginAttemptService loginAttemptService;
    private final TwoFactorService twoFactorService;

    @org.springframework.transaction.annotation.Transactional
    public LoginResponse login(LoginRequest request) {
        String identifier = request.identifier().trim();
        if (loginAttemptService.isLocked(identifier)) {
            throw new TooManyRequestsException(ErrorCode.TOO_MANY_LOGIN_ATTEMPTS, "Çok fazla hatalı deneme. Lütfen daha sonra tekrar deneyin.");
        }

        User user = (identifier.contains("@")
                        ? userRepository.findByEmail(identifier)
                        : userRepository.findByUsername(identifier))
                .orElseThrow(() -> failed(identifier));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw failed(identifier);
        }

        if (!user.isActive()) {
            throw new com.navigastro.backend.exception.ForbiddenException(ErrorCode.ACCOUNT_DISABLED, "Hesabınız devre dışı bırakılmış");
        }

        loginAttemptService.recordSuccess(identifier);
        // 2FA açıksa oturum anahtarı henüz verilmez: parola doğrulandı, ikinci adım (kod) beklenir.
        if (user.isTotpEnabled()) {
            return LoginResponse.challenge(jwtService.generateTwoFactorChallenge(user.getId()));
        }
        return completeLogin(user);
    }

    /** Parola sonrası ikinci adım: authenticator kodu ya da kurtarma kodu. */
    @org.springframework.transaction.annotation.Transactional
    public LoginResponse loginWithTwoFactor(String challenge, String code) {
        UUID userId;
        try {
            userId = jwtService.parseTwoFactorChallenge(challenge);
        } catch (io.jsonwebtoken.JwtException | IllegalArgumentException e) {
            throw new UnauthorizedException(ErrorCode.TWO_FACTOR_CHALLENGE_INVALID, "Doğrulama süresi doldu, lütfen yeniden giriş yapın");
        }
        User user = userRepository
                .findById(userId)
                .filter(u -> u.isActive() && u.isTotpEnabled())
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.TWO_FACTOR_CHALLENGE_INVALID, "Doğrulama süresi doldu, lütfen yeniden giriş yapın"));
        if (!twoFactorService.verifyLogin(user, code)) {
            throw new UnauthorizedException(ErrorCode.TWO_FACTOR_INVALID, "Doğrulama kodu hatalı");
        }
        return completeLogin(user);
    }

    private LoginResponse completeLogin(User user) {
        user.setLastLoginAt(java.time.Instant.now());
        userRepository.save(user);
        return LoginResponse.session(
                jwtService.generateToken(user.getId(), user.getRole()),
                user.getId(),
                user.getEmail(),
                user.getRole(),
                jwtService.expirationSeconds());
    }

    private UnauthorizedException failed(String identifier) {
        loginAttemptService.recordFailure(identifier);
        return invalidCredentials();
    }

    private UnauthorizedException invalidCredentials() {
        return new UnauthorizedException(ErrorCode.INVALID_CREDENTIALS, "E-posta/kullanıcı adı veya şifre hatalı");
    }
}
