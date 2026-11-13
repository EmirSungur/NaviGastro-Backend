package com.navigastro.backend;

import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit.jupiter.SpringExtension;

/**
 * Hız sınırı sayaçları (rate_limits) kendi işleminde commit edilir, testin geri alınan işlemine girmez:
 * testler birbirine ve önceki çalıştırmalara sızmasın diye her testten önce temizlenir.
 */
public class ClearRateLimits implements BeforeEachCallback {

    @Override
    public void beforeEach(ExtensionContext context) {
        SpringExtension.getApplicationContext(context).getBean(JdbcTemplate.class).update("delete from rate_limits");
    }
}
