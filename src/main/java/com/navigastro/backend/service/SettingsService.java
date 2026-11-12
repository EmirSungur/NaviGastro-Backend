package com.navigastro.backend.service;

import com.navigastro.backend.exception.UnauthorizedException;
import java.util.Map;
import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.dto.SettingsAdminResponse;
import com.navigastro.backend.dto.SettingsUpdateRequest;
import com.navigastro.backend.entity.Restaurant;
import com.navigastro.backend.entity.Settings;
import com.navigastro.backend.entity.User;
import com.navigastro.backend.exception.BadRequestException;
import com.navigastro.backend.repository.SettingsRepository;
import com.navigastro.backend.repository.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SettingsService {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}$");

    private final SettingsRepository settingsRepository;
    private final RestaurantService restaurantService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public SettingsAdminResponse getForAdmin(UUID userId, String slug) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        Settings settings = settingsRepository.findByRestaurantId(restaurant.getId()).orElse(null);
        return settings != null ? SettingsAdminResponse.from(settings) : null;
    }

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

    /** Şifre ister (hesap ele geçirilirse QR iptali önlensin) ve ayda 1 hakla sınırlanır. */
    @Transactional
    public SettingsAdminResponse regenerateQrToken(UUID userId, String slug, String password) {
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);

        User user = userRepository.findById(userId).orElseThrow(() -> new UnauthorizedException(ErrorCode.WRONG_PASSWORD, "Şifre hatalı"));
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new UnauthorizedException(ErrorCode.WRONG_PASSWORD, "Şifre hatalı");
        }

        Settings settings = settingsRepository.findByRestaurantId(restaurant.getId()).orElseGet(() -> {
            Settings s = new Settings();
            s.setRestaurantId(restaurant.getId());
            return s;
        });

        if (settings.getQrRegeneratedAt() != null) {
            Instant nextAllowed = QrPolicy.nextAllowed(settings.getQrRegeneratedAt());
            if (nextAllowed.isAfter(Instant.now())) {
                long daysLeft = Math.max(1, ChronoUnit.DAYS.between(Instant.now(), nextAllowed));
                throw new BadRequestException(
                        ErrorCode.QR_REGENERATE_LIMIT,
                        "Bu ay için QR yenileme hakkınız kalmadı. " + daysLeft + " gün sonra tekrar deneyin.",
                        Map.of("daysLeft", daysLeft));
            }
        }

        settings.setQrToken(QrPolicy.newToken());
        settings.setQrRegeneratedAt(Instant.now());
        return SettingsAdminResponse.from(settingsRepository.save(settings));
    }

    /** Zorunlu (NOT NULL) alanlar yalnızca doluysa yazılır; opsiyonel alanlar koşulsuz (null = temizle). Form her zaman tüm alanları gönderir. */
    /** E-posta ile değerlendirme açılacaksa geçerli alıcı adresi şart. */
    private void applyFeedback(Settings settings, SettingsUpdateRequest r) {
        String email = r.feedbackEmail() == null || r.feedbackEmail().isBlank() ? null : r.feedbackEmail().trim();
        boolean enabled = Boolean.TRUE.equals(r.feedbackByEmail());
        if (email != null && !EMAIL.matcher(email).matches()) {
            throw new BadRequestException(ErrorCode.FEEDBACK_EMAIL_INVALID, "Geçerli bir e-posta adresi girin");
        }
        if (enabled && email == null) {
            throw new BadRequestException(ErrorCode.FEEDBACK_EMAIL_REQUIRED, "E-posta ile değerlendirme için alıcı e-posta adresi gerekli");
        }
        settings.setFeedbackByEmail(enabled);
        settings.setFeedbackEmail(email);
        settings.setFeedbackReasons(FeedbackReasons.toStored(r.feedbackReasons()));
    }

    private void apply(Settings settings, SettingsUpdateRequest r) {
        if (r.name() != null) settings.setName(r.name());
        if (r.showLogoInMenu() != null) settings.setShowLogoInMenu(r.showLogoInMenu());
        if (r.coverImages() != null) settings.setCoverImages(r.coverImages());
        if (r.coverSlideSeconds() != null) settings.setCoverSlideSeconds(r.coverSlideSeconds());
        if (r.splashDurationMs() != null) settings.setSplashDurationMs(r.splashDurationMs());
        if (r.currency() != null) settings.setCurrency(r.currency());
        if (r.defaultLanguage() != null) settings.setDefaultLanguage(r.defaultLanguage());
        if (r.theme() != null) settings.setTheme(r.theme());
        if (r.nameFont() != null) settings.setNameFont(r.nameFont());
        if (r.applyFontEverywhere() != null) settings.setApplyFontEverywhere(r.applyFontEverywhere());
        if (r.categoryCards() != null) settings.setCategoryCards(r.categoryCards());
        if (r.cardGlow() != null) settings.setCardGlow(r.cardGlow());
        if (r.welcomeImages() != null) settings.setWelcomeImages(r.welcomeImages());
        if (r.welcomeSlideSeconds() != null) settings.setWelcomeSlideSeconds(r.welcomeSlideSeconds());

        settings.setLogoUrl(r.logoUrl());
        settings.setCoverImageUrl(r.coverImageUrl());
        settings.setThemeCustomColor(r.themeCustomColor());
        settings.setMenuBgColor(r.menuBgColor());
        settings.setMenuBgImageUrl(r.menuBgImageUrl());
        settings.setGoogleReviewUrl(r.googleReviewUrl());
        applyFeedback(settings, r);
        settings.setInstagramUrl(r.instagramUrl());
        settings.setTiktokUrl(r.tiktokUrl());
        settings.setXUrl(r.xUrl());
        settings.setFacebookUrl(r.facebookUrl());
        settings.setContactPhone(r.contactPhone());
        settings.setContactPhone2(r.contactPhone2());
        settings.setContactAddress(r.contactAddress());
        settings.setLocationUrl(r.locationUrl());
    }
}
