package com.navigastro.backend.service;

import com.navigastro.backend.dto.AllergenResponse;
import com.navigastro.backend.dto.CategoryResponse;
import com.navigastro.backend.dto.ProductResponse;
import com.navigastro.backend.dto.PublicMenuResponse;
import com.navigastro.backend.dto.SettingsPublicResponse;
import com.navigastro.backend.dto.StaffResponse;
import com.navigastro.backend.dto.TagResponse;
import com.navigastro.backend.entity.Restaurant;
import com.navigastro.backend.entity.Settings;
import com.navigastro.backend.repository.AllergenRepository;
import com.navigastro.backend.repository.CategoryRepository;
import com.navigastro.backend.repository.ProductRepository;
import com.navigastro.backend.repository.RestaurantRepository;
import com.navigastro.backend.repository.SettingsRepository;
import com.navigastro.backend.repository.StaffMemberRepository;
import com.navigastro.backend.repository.TagRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Bir restoranın herkese açık menü verisini veritabanından okur (önbelleksiz). */
@Component
@RequiredArgsConstructor
public class MenuSnapshotLoader {

    /** Önbelleğe alınan görünüm: durum, jeton (her istekte ayrıca doğrulanır) ve menü içeriği. */
    public record Snapshot(boolean active, String qrToken, PublicMenuResponse menu) {}

    private final RestaurantRepository restaurantRepository;
    private final SettingsRepository settingsRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final AllergenRepository allergenRepository;
    private final TagRepository tagRepository;
    private final StaffMemberRepository staffRepository;

    /** Restoran yoksa boş döner. */
    @Transactional(readOnly = true)
    public Optional<Snapshot> load(String slug) {
        Restaurant restaurant = restaurantRepository.findBySlug(slug).orElse(null);
        if (restaurant == null) {
            return Optional.empty();
        }
        if (!restaurant.isActive()) {
            return Optional.of(new Snapshot(false, null, null));
        }

        Settings settings = settingsRepository.findByRestaurantId(restaurant.getId()).orElse(null);
        SettingsPublicResponse settingsResponse = settings != null ? SettingsPublicResponse.from(settings) : null;

        var categories = categoryRepository
                .findByRestaurantIdAndIsActiveTrueOrderBySortOrderAsc(restaurant.getId()).stream()
                .map(CategoryResponse::from)
                .toList();

        var products = productRepository
                .findByRestaurantIdAndIsActiveTrueOrderBySortOrderAsc(restaurant.getId()).stream()
                .map(ProductResponse::from)
                .toList();

        var allergens = allergenRepository.findByRestaurantIdOrderBySortOrderAsc(restaurant.getId()).stream()
                .map(AllergenResponse::from)
                .toList();

        var tags = tagRepository.findByRestaurantIdOrderBySortOrderAsc(restaurant.getId()).stream()
                .map(TagResponse::from)
                .toList();

        // Personel yalnızca e-posta modu açıkken.
        var staff = settings != null && Boolean.TRUE.equals(settings.getFeedbackByEmail())
                ? staffRepository.findByRestaurantIdOrderBySortOrderAsc(restaurant.getId()).stream()
                        .map(StaffResponse::from)
                        .toList()
                : List.<StaffResponse>of();

        var menu = new PublicMenuResponse(true, null, settingsResponse, categories, products, allergens, tags, staff);
        return Optional.of(new Snapshot(true, settings != null ? settings.getQrToken() : null, menu));
    }
}
