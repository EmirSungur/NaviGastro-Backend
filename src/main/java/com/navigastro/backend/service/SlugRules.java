package com.navigastro.backend.service;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;

/**
 * Restoran adresi (slug) kuralları. Menü adresi /{slug}/menu olduğundan, uygulamanın kendi yollarıyla çakışan
 * adlar (ör. "admin", "api") slug olarak verilemez.
 */
public final class SlugRules {

    /** Uygulamanın kendi yolları ve statik dosya adları: slug olamaz. */
    public static final Set<String> RESERVED = Set.of(
            "admin", "superadmin", "api", "menu", "uploads", "login", "logout", "static", "assets", "public",
            "favicon", "icon", "apple-icon", "robots", "sitemap", "health", "actuator", "v3");

    /** Önerilen slug'ın en uzun hâli; çakışmada eklenen "-2" gibi son ek bunun üstüne gelir. */
    private static final int MAX_BASE_LENGTH = 40;

    private SlugRules() {}

    public static boolean isReserved(String slug) {
        return RESERVED.contains(slug);
    }

    /**
     * Restoran adından adres üretir: "Lezzet Sofrası" -> "lezzet-sofrasi". Türkçe harfler (ı, ğ, ü, ş, ö, ç) ve
     * aksanlar ASCII'ye çevrilir, harf/rakam dışındakiler tek tireye dönüşür. Kullanılabilir bir şey çıkmazsa ("")
     * döner; çağıran rastgele bir adrese düşer.
     */
    public static String slugify(String name) {
        if (name == null) {
            return "";
        }
        String s = name.trim().toLowerCase(Locale.ROOT).replace('ı', 'i').replace("ß", "ss");
        s = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        s = s.replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (s.length() > MAX_BASE_LENGTH) {
            s = s.substring(0, MAX_BASE_LENGTH).replaceAll("-+$", "");
        }
        return s.length() >= 3 ? s : "";
    }
}
