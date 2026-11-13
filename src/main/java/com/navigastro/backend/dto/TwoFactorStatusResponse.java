package com.navigastro.backend.dto;

public record TwoFactorStatusResponse(boolean enabled, int recoveryCodesLeft) {}
