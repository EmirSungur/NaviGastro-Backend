package com.navigastro.backend.controller;

import com.navigastro.backend.dto.ForgotPasswordRequest;
import com.navigastro.backend.dto.LoginRequest;
import com.navigastro.backend.dto.LoginResponse;
import com.navigastro.backend.dto.ResetPasswordRequest;
import com.navigastro.backend.service.AuthService;
import com.navigastro.backend.service.PasswordResetService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final PasswordResetService passwordResetService;

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    /** 2FA açık hesapta giriş ikinci adımı. */
    @PostMapping("/login/2fa")
    public LoginResponse loginTwoFactor(@Valid @RequestBody com.navigastro.backend.dto.TwoFactorLoginRequest request) {
        return authService.loginWithTwoFactor(request.challenge(), request.code());
    }

    /** Hesabın var olup olmadığı yanıttan anlaşılmaz: her durumda 204. */
    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request, HttpServletRequest http) {
        passwordResetService.request(request.email(), http.getRemoteAddr());
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.reset(request.token(), request.newPassword());
    }
}
