package com.navigastro.backend.service;

import com.navigastro.backend.dto.LoginRequest;
import com.navigastro.backend.dto.LoginResponse;
import com.navigastro.backend.entity.User;
import com.navigastro.backend.repository.UserRepository;
import com.navigastro.backend.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Kullanıcı adı bulunamasa da e-posta/şifre hatasıyla aynı genel mesaj döner — enumeration riskini azaltmak için. */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public LoginResponse login(LoginRequest request) {
        String identifier = request.identifier().trim();

        User user = (identifier.contains("@")
                        ? userRepository.findByEmail(identifier)
                        : userRepository.findByUsername(identifier))
                .orElseThrow(this::invalidCredentials);

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw invalidCredentials();
        }

        String token = jwtService.generateToken(user.getId(), user.getRole());
        return new LoginResponse(token, user.getId(), user.getEmail(), user.getRole());
    }

    private BadCredentialsException invalidCredentials() {
        return new BadCredentialsException("E-posta/kullanıcı adı veya şifre hatalı");
    }
}
