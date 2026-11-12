package com.navigastro.backend.service;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;

/** Slug kuralları; menü adresi /{slug}/menu olduğu için uygulama yollarıyla çakışan adlar (admin, api...) yasak. */
public final class SlugRules {

    public static final Set<String> RESERVED = Set.of(
            "admin", "superadmin", "api", "menu", "uploads", "login", "logout", "static", "assets", "public",
            "favicon", "icon", "apple-icon", "robots", "sitemap", "health", "actuator", "v3");

    private static final int MAX_BASE_LENGTH = 40;

    private SlugRules() {}

    public static boolean isReserved(String slug) {
        return RESERVED.contains(slug);
    }

    /** Adı adrese çevirir ("Lezzet Sofrası" -> "lezzet-sofrasi"); Türkçe harfler ASCII'ye. Kullanılabilir sonuç yoksa "" döner. */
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
