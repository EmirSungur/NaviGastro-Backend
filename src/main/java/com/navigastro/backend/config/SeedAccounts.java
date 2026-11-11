package com.navigastro.backend.config;

import java.util.Map;

/**
 * Migration'larla her ortama gelen, şifresi dosyalarda açıkça yazan hesaplar (e-posta -> varsayılan şifre).
 * Süper admin panelinde uyarı göstermek ve prod'da bu hesapları devre dışı bırakmak için kullanılır.
 */
public final class SeedAccounts {

    public static final Map<String, String> DEFAULT_PASSWORDS =
            Map.of("test@navigastro.dev", "test1234", "superadmin@navigastro.dev", "superadmin123");

    private SeedAccounts() {}
}
