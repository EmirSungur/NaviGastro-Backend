package com.navigastro.backend.dto;

import com.navigastro.backend.entity.Settings;
import java.util.List;

/** Müşteri menüsünde kullanılır — get_public_menu RPC'sindeki gibi qrToken asla dahil edilmez. */
public record SettingsPublicResponse(
        String name,
        String logoUrl,
        boolean showLogoInMenu,
        String coverImageUrl,
        List<String> coverImages,
        int coverSlideSeconds,
        int splashDurationMs,
        String currency,
        String defaultLanguage,
        String theme,
        String themeCustomColor,
        String menuBgColor,
        String menuBgImageUrl,
        String nameFont,
        boolean applyFontEverywhere,
        boolean categoryCards,
        boolean cardGlow,
        String googleReviewUrl,
        String instagramUrl,
        String tiktokUrl,
        String xUrl,
        String facebookUrl,
        String contactPhone,
        String contactPhone2,
        String contactAddress,
        String locationUrl,
        List<String> welcomeImages,
        int welcomeSlideSeconds) {

    public static SettingsPublicResponse from(Settings s) {
        return new SettingsPublicResponse(
                s.getName(),
                s.getLogoUrl(),
                s.getShowLogoInMenu(),
                s.getCoverImageUrl(),
                s.getCoverImages(),
                s.getCoverSlideSeconds(),
                s.getSplashDurationMs(),
                s.getCurrency(),
                s.getDefaultLanguage(),
                s.getTheme(),
                s.getThemeCustomColor(),
                s.getMenuBgColor(),
                s.getMenuBgImageUrl(),
                s.getNameFont(),
                s.getApplyFontEverywhere(),
                s.getCategoryCards(),
                s.getCardGlow(),
                s.getGoogleReviewUrl(),
                s.getInstagramUrl(),
                s.getTiktokUrl(),
                s.getXUrl(),
                s.getFacebookUrl(),
                s.getContactPhone(),
                s.getContactPhone2(),
                s.getContactAddress(),
                s.getLocationUrl(),
                s.getWelcomeImages(),
                s.getWelcomeSlideSeconds());
    }
}
