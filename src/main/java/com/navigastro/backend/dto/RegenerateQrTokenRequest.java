package com.navigastro.backend.dto;

import jakarta.validation.constraints.NotBlank;

public record RegenerateQrTokenRequest(@NotBlank String password) {}
