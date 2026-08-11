package com.navigastro.backend.service;

import com.navigastro.backend.dto.RestaurantSummary;
import com.navigastro.backend.entity.Restaurant;
import com.navigastro.backend.entity.RestaurantAdmin;
import com.navigastro.backend.exception.ForbiddenException;
import com.navigastro.backend.exception.NotFoundException;
import com.navigastro.backend.repository.RestaurantAdminRepository;
import com.navigastro.backend.repository.RestaurantRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Restoran erişim/yetki kontrollerinin merkezi yeri — eski Supabase şemasındaki
 * is_admin_of() RLS fonksiyonunun karşılığı. Diğer tüm domain servisleri (Category,
 * Product, Allergen, Tag, Settings) tenant kontrolü için requireAdminAccess'i çağırır.
 */
@Service
@RequiredArgsConstructor
public class RestaurantService {

    private final RestaurantRepository restaurantRepository;
    private final RestaurantAdminRepository restaurantAdminRepository;

    public List<RestaurantSummary> listForUser(UUID userId) {
        List<UUID> restaurantIds =
                restaurantAdminRepository.findByUserId(userId).stream().map(RestaurantAdmin::getRestaurantId).toList();

        if (restaurantIds.isEmpty()) {
            return List.of();
        }

        return restaurantRepository.findAllById(restaurantIds).stream()
                .map(RestaurantSummary::from)
                .toList();
    }

    public boolean isAdminOf(UUID userId, UUID restaurantId) {
        return restaurantAdminRepository.existsByUserIdAndRestaurantId(userId, restaurantId);
    }

    /** Slug'a göre restoranı bulur ve kullanıcının bu restoranın admini olduğunu doğrular. */
    public Restaurant requireAdminAccess(UUID userId, String slug) {
        Restaurant restaurant = requireBySlug(slug);
        if (!isAdminOf(userId, restaurant.getId())) {
            throw new ForbiddenException("Bu restoranın admini değilsiniz");
        }
        return restaurant;
    }

    public Restaurant requireBySlug(String slug) {
        return restaurantRepository.findBySlug(slug).orElseThrow(() -> new NotFoundException("Restoran bulunamadı: " + slug));
    }
}
