package com.navigastro.backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Tek kaynak application.yml; frontend bunları GET /api/config ile okur. */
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
