package com.navigastro.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "settings")
@Getter
@Setter
@NoArgsConstructor
public class Settings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "restaurant_id", nullable = false, unique = true)
    private UUID restaurantId;

    @Column(nullable = false)
    private String name = "Restoran";

    @Column(name = "logo_url")
    private String logoUrl;

    @Column(name = "show_logo_in_menu", nullable = false)
    private Boolean showLogoInMenu = true;

    @Column(name = "cover_image_url")
    private String coverImageUrl;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "cover_images", nullable = false)
    private List<String> coverImages = new ArrayList<>();

    @Column(name = "cover_slide_seconds", nullable = false)
    private Integer coverSlideSeconds = 5;

    @Column(name = "splash_duration_ms", nullable = false)
    private Integer splashDurationMs = 800;

    @Column(nullable = false)
    private String currency = "TRY";

    @Column(name = "default_language", nullable = false)
    private String defaultLanguage = "tr";

    @Column(name = "qr_token", nullable = false)
    private String qrToken;

    @Column(name = "qr_regenerated_at")
    private Instant qrRegeneratedAt;

    @Column(nullable = false)
    private String theme = "emerald";

    @Column(name = "theme_custom_color")
    private String themeCustomColor;

    @Column(name = "menu_bg_color")
    private String menuBgColor;

    @Column(name = "menu_bg_image_url")
    private String menuBgImageUrl;

    @Column(name = "name_font", nullable = false)
    private String nameFont = "default";

    @Column(name = "apply_font_everywhere", nullable = false)
    private Boolean applyFontEverywhere = false;

    @Column(name = "category_cards", nullable = false)
    private Boolean categoryCards = false;

    @Column(name = "card_glow", nullable = false)
    private Boolean cardGlow = true;

    @Column(name = "google_review_url")
    private String googleReviewUrl;

    /** true: "Bizi Değerlendirin" müşteri formunu açar ve sonucu feedbackEmail adresine gönderir; false: Google bağlantısı. */
    @Column(name = "feedback_by_email", nullable = false)
    private Boolean feedbackByEmail = false;

    @Column(name = "feedback_email")
    private String feedbackEmail;

    /** Düşük puandaki hazır sebepler; null = varsayılanlar (bkz. FeedbackReasons). Öğe: {id, tr, en, ru, de}. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "feedback_reasons")
    private List<Map<String, String>> feedbackReasons;

    @Column(name = "instagram_url")
    private String instagramUrl;

    @Column(name = "tiktok_url")
    private String tiktokUrl;

    @Column(name = "x_url")
    private String xUrl;

    @Column(name = "facebook_url")
    private String facebookUrl;

    @Column(name = "contact_phone")
    private String contactPhone;

    @Column(name = "contact_phone_2")
    private String contactPhone2;

    @Column(name = "contact_address")
    private String contactAddress;

    @Column(name = "location_url")
    private String locationUrl;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "welcome_images", nullable = false)
    private List<String> welcomeImages = new ArrayList<>();

    @Column(name = "welcome_slide_seconds", nullable = false)
    private Integer welcomeSlideSeconds = 5;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        if (qrToken == null) {
            qrToken = com.navigastro.backend.service.QrPolicy.newToken();
        }
        updatedAt = Instant.now();
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
