package com.navigastro.backend.controller;

import com.navigastro.backend.config.AppLimits;
import com.navigastro.backend.dto.AppConfigResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Herkese açık, gizli olmayan uygulama sınırları. */
@RestController
@RequestMapping("/api/config")
@RequiredArgsConstructor
public class AppConfigController {

    private final AppLimits limits;

    @GetMapping
    public AppConfigResponse config() {
        return new AppConfigResponse(limits.maxImageBytes(), limits.passwordMinLength());
    }
}
