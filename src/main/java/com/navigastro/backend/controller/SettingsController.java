package com.navigastro.backend.controller;

import com.navigastro.backend.dto.RegenerateQrTokenRequest;
import com.navigastro.backend.dto.SettingsAdminResponse;
import com.navigastro.backend.dto.SettingsUpdateRequest;
import com.navigastro.backend.security.CurrentUser;
import com.navigastro.backend.service.SettingsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/{slug}/settings")
@RequiredArgsConstructor
public class SettingsController {

    private final SettingsService settingsService;

    @GetMapping
    public SettingsAdminResponse get(Authentication authentication, @PathVariable String slug) {
        return settingsService.getForAdmin(CurrentUser.id(authentication), slug);
    }

    @PutMapping
    public SettingsAdminResponse update(
            Authentication authentication, @PathVariable String slug, @RequestBody SettingsUpdateRequest request) {
        return settingsService.upsert(CurrentUser.id(authentication), slug, request);
    }

    @PostMapping("/qr-token/regenerate")
    public SettingsAdminResponse regenerateQrToken(
            Authentication authentication,
            @PathVariable String slug,
            @Valid @RequestBody RegenerateQrTokenRequest request) {
        return settingsService.regenerateQrToken(CurrentUser.id(authentication), slug, request.password());
    }
}
