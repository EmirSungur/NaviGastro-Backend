package com.navigastro.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** slug/adminUsername boşsa otomatik/atanmaz. */
public record OnboardingRequest(
        @NotBlank String restaurantName,
        String slug,
        @NotBlank @Email String adminEmail,
        String adminUsername,
        @NotBlank String adminPassword) {}
