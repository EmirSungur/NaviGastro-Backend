package com.navigastro.backend.dto;

import org.jspecify.annotations.Nullable;
import com.navigastro.backend.entity.Settings;
import java.util.List;

/** Müşteri menüsünde kullanılır — qrToken asla dahil edilmez. */
public record SettingsPublicResponse(
        String name,
        @Nullable String logoUrl,
        boolean showLogoInMenu,
        @Nullable String coverImageUrl,
        List<String> coverImages,
        int coverSlideSeconds,
        int splashDurationMs,
        String currency,
        String defaultLanguage,
        String theme,
        @Nullable String themeCustomColor,
        @Nullable String menuBgColor,
        @Nullable String menuBgImageUrl,
        String nameFont,
        boolean applyFontEverywhere,
        boolean categoryCards,
        boolean cardGlow,
        @Nullable String googleReviewUrl,
        boolean feedbackByEmail,
        List<FeedbackReasonItem> feedbackReasons,
        @Nullable String instagramUrl,
        @Nullable String tiktokUrl,
        @Nullable String xUrl,
        @Nullable String facebookUrl,
        @Nullable String contactPhone,
        @Nullable String contactPhone2,
        @Nullable String contactAddress,
        @Nullable String locationUrl,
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
                s.getFeedbackByEmail(),
                com.navigastro.backend.service.FeedbackReasons.resolve(s.getFeedbackReasons()),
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
