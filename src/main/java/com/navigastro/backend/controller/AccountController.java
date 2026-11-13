package com.navigastro.backend.controller;

import com.navigastro.backend.dto.RecoveryCodesResponse;
import com.navigastro.backend.dto.TwoFactorCodeRequest;
import com.navigastro.backend.dto.TwoFactorDisableRequest;
import com.navigastro.backend.dto.TwoFactorSetupResponse;
import com.navigastro.backend.dto.TwoFactorStatusResponse;
import com.navigastro.backend.security.CurrentUser;
import com.navigastro.backend.service.TwoFactorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Giriş yapmış kullanıcının kendi hesabı: iki aşamalı doğrulama. */
@RestController
@RequestMapping("/api/account/2fa")
@RequiredArgsConstructor
public class AccountController {

    private final TwoFactorService twoFactor;

    @GetMapping
    public TwoFactorStatusResponse status(Authentication authentication) {
        return twoFactor.status(CurrentUser.id(authentication));
    }

    @PostMapping("/setup")
    public TwoFactorSetupResponse setup(Authentication authentication) {
        return twoFactor.setup(CurrentUser.id(authentication));
    }

    @PostMapping("/enable")
    public RecoveryCodesResponse enable(Authentication authentication, @Valid @RequestBody TwoFactorCodeRequest request) {
        return twoFactor.enable(CurrentUser.id(authentication), request.code());
    }

    @PostMapping("/disable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disable(Authentication authentication, @Valid @RequestBody TwoFactorDisableRequest request) {
        twoFactor.disable(CurrentUser.id(authentication), request.password(), request.code());
    }
}
