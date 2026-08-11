package com.navigastro.backend.security;

import java.util.UUID;
import org.springframework.security.core.Authentication;

/** JwtAuthenticationFilter, doğrulanmış kullanıcının id'sini Authentication.getName()'e yazar. */
public final class CurrentUser {

    private CurrentUser() {}

    public static UUID id(Authentication authentication) {
        return UUID.fromString(authentication.getName());
    }
}
