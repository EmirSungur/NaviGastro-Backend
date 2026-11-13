package com.navigastro.backend.dto;

import jakarta.validation.constraints.NotBlank;

public record TwoFactorLoginRequest(@NotBlank String challenge, @NotBlank String code) {}
