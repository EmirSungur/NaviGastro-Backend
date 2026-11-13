package com.navigastro.backend.dto;

/** secret: elle girilecek Base32 anahtar; otpauthUrl: QR kod olarak gösterilecek adres. */
public record TwoFactorSetupResponse(String secret, String otpauthUrl) {}
