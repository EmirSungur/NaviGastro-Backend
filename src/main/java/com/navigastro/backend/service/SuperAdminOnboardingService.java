package com.navigastro.backend.service;

import com.navigastro.backend.dto.OnboardingRequest;
import com.navigastro.backend.dto.OnboardingResponse;
import com.navigastro.backend.dto.SuperAdminRestaurantRequest;
import com.navigastro.backend.dto.SuperAdminRestaurantResponse;
import com.navigastro.backend.dto.SuperAdminUserRequest;
import com.navigastro.backend.dto.SuperAdminUserResponse;
import com.navigastro.backend.entity.UserRole;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Yeni müşteriyi tek adımda sisteme alır: restoran + yöneticisi + atama. Tek işlemdir (transaction):
 * yönetici oluşturulamazsa (ör. e-posta kullanımda) restoran da oluşturulmaz, yarım kayıt kalmaz.
 */
@Service
@RequiredArgsConstructor
public class SuperAdminOnboardingService {

    private final SuperAdminRestaurantService restaurantService;
    private final SuperAdminUserService userService;

    @Transactional
    public OnboardingResponse onboard(OnboardingRequest request) {
        SuperAdminRestaurantResponse restaurant =
                restaurantService.create(new SuperAdminRestaurantRequest(request.restaurantName(), request.slug()));
        SuperAdminUserResponse admin = userService.create(new SuperAdminUserRequest(
                request.adminEmail(),
                request.adminUsername(),
                request.adminPassword(),
                UserRole.RESTAURANT_ADMIN,
                List.of(restaurant.id())));
        // Yanıtta yönetici sayısı doğru görünsün diye restoran yeniden okunur.
        SuperAdminRestaurantResponse fresh = restaurantService.list().stream()
                .filter(r -> r.id().equals(restaurant.id()))
                .findFirst()
                .orElse(restaurant);
        return new OnboardingResponse(fresh, admin);
    }
}
