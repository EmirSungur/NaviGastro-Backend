package com.navigastro.backend.service;

import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.dto.RestaurantSummary;
import com.navigastro.backend.entity.Restaurant;
import com.navigastro.backend.entity.RestaurantAdmin;
import com.navigastro.backend.entity.UserRole;
import com.navigastro.backend.exception.ForbiddenException;
import com.navigastro.backend.exception.NotFoundException;
import com.navigastro.backend.repository.RestaurantAdminRepository;
import com.navigastro.backend.repository.RestaurantRepository;
import com.navigastro.backend.repository.UserRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Restoran erişim/yetki kontrollerinin merkezi yeri — diğer tüm domain servisleri tenant kontrolü için requireAdminAccess'i çağırır. */
@Service
@RequiredArgsConstructor
public class RestaurantService {

    private final RestaurantRepository restaurantRepository;
    private final RestaurantAdminRepository restaurantAdminRepository;
    private final UserRepository userRepository;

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

    /**
     * Slug'a göre restoranı bulur ve kullanıcının erişim hakkını doğrular.
     *
     * <p>Normal kullanıcı yalnızca kendi restoranlarına erişebilir. Süper admin ise
     * destek/denetim amacıyla her restorana erişebilir — rol sorgusu yalnızca üyelik
     * kontrolü başarısız olduğunda çalışır, yani normal akışa ek maliyet getirmez.
     */
    public Restaurant requireAdminAccess(UUID userId, String slug) {
        Restaurant restaurant = requireBySlug(slug);
        if (isAdminOf(userId, restaurant.getId()) || isSuperAdmin(userId)) {
            return restaurant;
        }
        throw new ForbiddenException(ErrorCode.NOT_RESTAURANT_ADMIN, "Bu restoranın admini değilsiniz");
    }

    public boolean isSuperAdmin(UUID userId) {
        return userRepository
                .findById(userId)
                .map(user -> user.getRole() == UserRole.SUPER_ADMIN)
                .orElse(false);
    }

    /**
     * Kullanıcı bu restoranı yönetiyor mu, yoksa süper admin olarak mı görüntülüyor?
     * Frontend bu bilgiyle "başkasının restoranındasın" uyarısını ve düzenleme kilidini gösterir.
     */
    public boolean isSuperAdminView(UUID userId, UUID restaurantId) {
        return !isAdminOf(userId, restaurantId) && isSuperAdmin(userId);
    }

    public Restaurant requireBySlug(String slug) {
        return restaurantRepository.findBySlug(slug).orElseThrow(() -> new NotFoundException(ErrorCode.RESTAURANT_NOT_FOUND, "Restoran bulunamadı: " + slug));
    }
}
