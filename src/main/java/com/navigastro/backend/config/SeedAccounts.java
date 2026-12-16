package com.navigastro.backend.config;

import java.util.Map;

/** Migration'larla gelen, şifresi açık hesaplar (e-posta -> şifre); panelde uyarı ve prod'da devre dışı bırakma için. */
public final class SeedAccounts {

    public static final Map<String, String> DEFAULT_PASSWORDS =
            Map.of(
                    "test@navigastro.dev", "test1234",
                    "superadmin@navigastro.dev", "superadmin123",
                    "demo@navigastro.dev", "demo1234");

    private SeedAccounts() {}
}
