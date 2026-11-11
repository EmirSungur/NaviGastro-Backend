package com.navigastro.backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * "prod" profilinde geliştirme varsayılanlarıyla açılmayı engeller: JWT sırrı veya
 * veritabanı şifresi varsayılan değerdeyse uygulama başlamaz.
 */
@Component
@Profile("prod")
public class ProdConfigGuard {

    public ProdConfigGuard(
            @Value("${navigastro.jwt.secret}") String jwtSecret,
            @Value("${spring.datasource.password}") String dbPassword) {
        if (jwtSecret.startsWith("dev-only-")) {
            throw new IllegalStateException("prod profilinde JWT_SECRET ortam değişkeni verilmeli");
        }
        if ("123".equals(dbPassword)) {
            throw new IllegalStateException("prod profilinde DB_PASSWORD ortam değişkeni verilmeli");
        }
    }
}
