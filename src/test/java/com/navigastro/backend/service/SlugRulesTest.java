package com.navigastro.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SlugRulesTest {

    @Test
    void slugifyTransliteratesTurkishLetters() {
        assertEquals("lezzet-sofrasi", SlugRules.slugify("Lezzet Sofrası"));
        assertEquals("cig-kofte-evi", SlugRules.slugify("  Çiğ Köfte  Evi! "));
        assertEquals("istanbul-grill", SlugRules.slugify("İstanbul Grill"));
    }

    @Test
    void slugifyReturnsEmptyWhenNothingUsable() {
        assertEquals("", SlugRules.slugify("!!"));
        assertEquals("", SlugRules.slugify(null));
    }

    @Test
    void reservedNamesAreDetected() {
        assertTrue(SlugRules.isReserved("admin"));
        assertTrue(SlugRules.isReserved("api"));
    }

    @Test
    void newTokenIsShortAndUnambiguous() {
        String token = QrPolicy.newToken();
        assertEquals(QrPolicy.TOKEN_LENGTH, token.length());
        assertTrue(token.matches("[2-9a-hj-km-np-z]{8}"));
    }
}
