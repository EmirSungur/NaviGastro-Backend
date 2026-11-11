package com.navigastro.backend.service;

import com.navigastro.backend.exception.UnauthorizedException;
import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.dto.LoginRequest;
import com.navigastro.backend.dto.LoginResponse;
import com.navigastro.backend.entity.User;
import com.navigastro.backend.exception.TooManyRequestsException;
import com.navigastro.backend.repository.UserRepository;
import com.navigastro.backend.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Kullanıcı adı bulunamasa da e-posta/şifre hatasıyla aynı genel mesaj döner — enumeration riskini azaltmak için. */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginAttemptService loginAttemptService;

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
        user.setLastLoginAt(java.time.Instant.now());
        userRepository.save(user);
        String token = jwtService.generateToken(user.getId(), user.getRole());
        return new LoginResponse(
                token, user.getId(), user.getEmail(), user.getRole(), jwtService.expirationSeconds());
    }

    private UnauthorizedException failed(String identifier) {
        loginAttemptService.recordFailure(identifier);
        return invalidCredentials();
    }

    private UnauthorizedException invalidCredentials() {
        return new UnauthorizedException(ErrorCode.INVALID_CREDENTIALS, "E-posta/kullanıcı adı veya şifre hatalı");
    }
}
