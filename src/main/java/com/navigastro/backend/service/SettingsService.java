package com.navigastro.backend.service;

import com.navigastro.backend.dto.SettingsAdminResponse;
import com.navigastro.backend.dto.SettingsPublicResponse;
import com.navigastro.backend.dto.SettingsUpdateRequest;
import com.navigastro.backend.entity.Restaurant;
import com.navigastro.backend.entity.Settings;
import com.navigastro.backend.entity.User;
import com.navigastro.backend.exception.BadRequestException;
import com.navigastro.backend.repository.SettingsRepository;
import com.navigastro.backend.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SettingsService {

    /** QR kodu ayda en fazla bu kadar (1) kez yenilenebilir. */
    private static final Duration QR_REGENERATE_COOLDOWN = Duration.ofDays(30);

    private final SettingsRepository settingsRepository;
    private final RestaurantService restaurantService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public SettingsPublicResponse getPublic(UUID restaurantId) {
        return settingsRepository.findByRestaurantId(restaurantId).map(SettingsPublicResponse::from).orElse(null);
    }

    public SettingsAdminResponse getForAdmin(UUID userId, String slug) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        Settings settings = settingsRepository.findByRestaurantId(restaurant.getId()).orElse(null);
        return settings != null ? SettingsAdminResponse.from(settings) : null;
    }

    /** Ayarlar satırı yoksa create, varsa update — ilk "Kaydet"te otomatik oluşur. */
    @Transactional
    public SettingsAdminResponse upsert(UUID userId, String slug, SettingsUpdateRequest request) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        Settings settings = settingsRepository.findByRestaurantId(restaurant.getId()).orElseGet(() -> {
            Settings s = new Settings();
            s.setRestaurantId(restaurant.getId());
            return s;
        });
        apply(settings, request);
        return SettingsAdminResponse.from(settingsRepository.save(settings));
    }

    /**
     * QR yenileme, hesabı ele geçiren birinin restoranın QR kodunu iptal edip müşterilerin eski
     * kodu tarayamaz hale getirmesini önlemek için kullanıcının şifresini ister; ayrıca kötüye
     * kullanımı (ör. yanlışlıkla tekrar tekrar yenileme) sınırlamak için ayda 1 hakla kısıtlanır.
     */
    @Transactional
    public SettingsAdminResponse regenerateQrToken(UUID userId, String slug, String password) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);

        User user = userRepository.findById(userId).orElseThrow(() -> new BadCredentialsException("Şifre hatalı"));
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new BadCredentialsException("Şifre hatalı");
        }

        Settings settings = settingsRepository.findByRestaurantId(restaurant.getId()).orElseGet(() -> {
            Settings s = new Settings();
            s.setRestaurantId(restaurant.getId());
            return s;
        });

        if (settings.getQrRegeneratedAt() != null) {
            Instant nextAllowed = settings.getQrRegeneratedAt().plus(QR_REGENERATE_COOLDOWN);
            if (nextAllowed.isAfter(Instant.now())) {
                long daysLeft = Math.max(1, ChronoUnit.DAYS.between(Instant.now(), nextAllowed));
                throw new BadRequestException(
                        "Bu ay için QR yenileme hakkınız kalmadı. " + daysLeft + " gün sonra tekrar deneyin.");
            }
        }

        settings.setQrToken(UUID.randomUUID().toString());
        settings.setQrRegeneratedAt(Instant.now());
        return SettingsAdminResponse.from(settingsRepository.save(settings));
    }

    private void apply(Settings settings, SettingsUpdateRequest r) {
        if (r.name() != null) settings.setName(r.name());
        if (r.logoUrl() != null) settings.setLogoUrl(r.logoUrl());
        if (r.showLogoInMenu() != null) settings.setShowLogoInMenu(r.showLogoInMenu());
        if (r.coverImageUrl() != null) settings.setCoverImageUrl(r.coverImageUrl());
        if (r.coverImages() != null) settings.setCoverImages(r.coverImages());
        if (r.coverSlideSeconds() != null) settings.setCoverSlideSeconds(r.coverSlideSeconds());
        if (r.splashDurationMs() != null) settings.setSplashDurationMs(r.splashDurationMs());
        if (r.currency() != null) settings.setCurrency(r.currency());
        if (r.defaultLanguage() != null) settings.setDefaultLanguage(r.defaultLanguage());
        if (r.theme() != null) settings.setTheme(r.theme());
        if (r.themeCustomColor() != null) settings.setThemeCustomColor(r.themeCustomColor());
        if (r.menuBgColor() != null) settings.setMenuBgColor(r.menuBgColor());
        if (r.menuBgImageUrl() != null) settings.setMenuBgImageUrl(r.menuBgImageUrl());
        if (r.nameFont() != null) settings.setNameFont(r.nameFont());
        if (r.applyFontEverywhere() != null) settings.setApplyFontEverywhere(r.applyFontEverywhere());
        if (r.categoryCards() != null) settings.setCategoryCards(r.categoryCards());
        if (r.cardGlow() != null) settings.setCardGlow(r.cardGlow());
        if (r.googleReviewUrl() != null) settings.setGoogleReviewUrl(r.googleReviewUrl());
        if (r.instagramUrl() != null) settings.setInstagramUrl(r.instagramUrl());
        if (r.tiktokUrl() != null) settings.setTiktokUrl(r.tiktokUrl());
        if (r.xUrl() != null) settings.setXUrl(r.xUrl());
        if (r.facebookUrl() != null) settings.setFacebookUrl(r.facebookUrl());
        if (r.contactPhone() != null) settings.setContactPhone(r.contactPhone());
        if (r.contactPhone2() != null) settings.setContactPhone2(r.contactPhone2());
        if (r.contactAddress() != null) settings.setContactAddress(r.contactAddress());
        if (r.locationUrl() != null) settings.setLocationUrl(r.locationUrl());
    }
}
