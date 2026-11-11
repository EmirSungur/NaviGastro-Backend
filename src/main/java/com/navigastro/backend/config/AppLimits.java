package com.navigastro.backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Hem backend'in uyguladığı hem istemcinin kullanıcıyı önceden uyarmak için bilmesi gereken sınırlar.
 * Tek kaynak application.yml'dir; frontend bunları GET /api/config ile okur, kendi kopyasını tutmaz.
 */
@Component
public class AppLimits {

    private final long maxImageBytes;
    private final int passwordMinLength;

    public AppLimits(
            @Value("${navigastro.limits.max-image-bytes}") long maxImageBytes,
            @Value("${navigastro.limits.password-min-length}") int passwordMinLength) {
        this.maxImageBytes = maxImageBytes;
        this.passwordMinLength = passwordMinLength;
    }

    public long maxImageBytes() {
        return maxImageBytes;
    }

    public int passwordMinLength() {
        return passwordMinLength;
    }
}
