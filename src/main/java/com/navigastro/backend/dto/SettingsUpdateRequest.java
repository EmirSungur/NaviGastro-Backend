package com.navigastro.backend.dto;

import java.util.List;

/** qrToken bilerek yok — o ayrı bir "QR yenile" endpoint'iyle değiştirilir. */
public record SettingsUpdateRequest(
        String name,
        String logoUrl,
        Boolean showLogoInMenu,
        String coverImageUrl,
        List<String> coverImages,
        Integer coverSlideSeconds,
        Integer splashDurationMs,
        String currency,
        String defaultLanguage,
        String theme,
        String themeCustomColor,
        String menuBgColor,
        String menuBgImageUrl,
        String nameFont,
        Boolean applyFontEverywhere,
        Boolean categoryCards,
        Boolean cardGlow,
        String googleReviewUrl,
        Boolean feedbackByEmail,
        String feedbackEmail,
        List<FeedbackReasonItem> feedbackReasons,
        String instagramUrl,
        String tiktokUrl,
        String xUrl,
        String facebookUrl,
        String contactPhone,
        String contactPhone2,
        String contactAddress,
        String locationUrl,
        List<String> welcomeImages,
        Integer welcomeSlideSeconds) {}
