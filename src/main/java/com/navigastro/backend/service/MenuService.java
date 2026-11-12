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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Tek çağrıda ayarlar + kategoriler + ürünler + alerjenler + etiketleri birleştirir; qr_token response'a hiç dahil edilmez. */
@Service
@RequiredArgsConstructor
public class MenuService {

    private final RestaurantRepository restaurantRepository;
    private final SettingsRepository settingsRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final AllergenRepository allergenRepository;
    private final TagRepository tagRepository;
    private final StaffMemberRepository staffRepository;

    @Transactional(readOnly = true)
    public PublicMenuResponse getPublicMenu(String slug, String token) {
        Restaurant restaurant = restaurantRepository.findBySlug(slug).orElse(null);
        if (restaurant == null) {
            return PublicMenuResponse.failure("not_found");
        }

        if (!restaurant.isActive()) {
            return PublicMenuResponse.failure("inactive");
        }

        Settings settings = settingsRepository.findByRestaurantId(restaurant.getId()).orElse(null);
        String qrToken = settings != null ? settings.getQrToken() : null;

        if (qrToken != null && !qrToken.equals(token)) {
            return PublicMenuResponse.failure("invalid_token");
        }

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

        // Personel yalnızca e-posta ile değerlendirme açıkken menüye girer; kapalıyken boş liste döner.
        var staff = settings != null && Boolean.TRUE.equals(settings.getFeedbackByEmail())
                ? staffRepository.findByRestaurantIdOrderBySortOrderAsc(restaurant.getId()).stream()
                        .map(StaffResponse::from)
                        .toList()
                : java.util.List.<StaffResponse>of();

        return new PublicMenuResponse(true, null, settingsResponse, categories, products, allergens, tags, staff);
    }
}
