package com.navigastro.backend.dto;

import org.jspecify.annotations.Nullable;
import com.navigastro.backend.entity.Settings;
import java.time.Instant;
import com.navigastro.backend.service.QrPolicy;
import java.util.List;
import java.util.UUID;

/** Admin panelinde kullanılır — public menü cevabından farklı olarak qrToken içerir. */
public record SettingsAdminResponse(
        UUID restaurantId,
        String name,
        @Nullable String logoUrl,
        boolean showLogoInMenu,
        @Nullable String coverImageUrl,
        List<String> coverImages,
        int coverSlideSeconds,
        int splashDurationMs,
        String currency,
        String defaultLanguage,
        @Nullable String qrToken,
        @Nullable Instant qrRegeneratedAt,
        /** Bir sonraki QR yenilemenin izinli olduğu an (kural backend'de: QrPolicy). Hiç yenilenmediyse null. */
        @Nullable Instant qrNextRegenerationAt,
        boolean qrCanRegenerate,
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
        @Nullable String feedbackEmail,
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

    public static SettingsAdminResponse from(Settings s) {
        return new SettingsAdminResponse(
                s.getRestaurantId(),
                s.getName(),
                s.getLogoUrl(),
                s.getShowLogoInMenu(),
                s.getCoverImageUrl(),
                s.getCoverImages(),
                s.getCoverSlideSeconds(),
                s.getSplashDurationMs(),
                s.getCurrency(),
                s.getDefaultLanguage(),
                s.getQrToken(),
                s.getQrRegeneratedAt(),
                QrPolicy.nextAllowed(s.getQrRegeneratedAt()),
                QrPolicy.canRegenerateNow(s.getQrRegeneratedAt()),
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
                s.getFeedbackEmail(),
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
