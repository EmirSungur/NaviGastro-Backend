package com.navigastro.backend.dto;

import jakarta.validation.constraints.NotBlank;

/** identifier e-posta ya da (varsa) kullanıcı adı olabilir. */
public record LoginRequest(@NotBlank String identifier, @NotBlank String password) {}
