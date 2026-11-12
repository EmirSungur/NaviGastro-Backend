package com.navigastro.backend.controller;

import com.navigastro.backend.dto.RestaurantAccessResponse;
import com.navigastro.backend.dto.RestaurantSummary;
import com.navigastro.backend.entity.Restaurant;
import com.navigastro.backend.security.CurrentUser;
import com.navigastro.backend.service.RestaurantService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/restaurants")
@RequiredArgsConstructor
public class RestaurantController {

    private final RestaurantService restaurantService;

    /** Giriş yapan kullanıcının admini olduğu restoranlar — birden fazlaysa frontend seçim ekranı gösterir. */
    @GetMapping("/me")
    public List<RestaurantSummary> listMine(Authentication authentication) {
        return restaurantService.listForUser(CurrentUser.id(authentication));
    }

    /**
     * Panel bir restoranı açarken erişimi buradan doğrular. Yetki yoksa 403 döner;
     * süper admin başkasının restoranını açıyorsa superAdminView=true gelir.
     */
    @GetMapping("/{slug}/access")
    public RestaurantAccessResponse access(Authentication authentication, @PathVariable String slug) {
        UUID userId = CurrentUser.id(authentication);
        Restaurant restaurant = restaurantService.requireAdminAccess(userId, slug);
        return RestaurantAccessResponse.from(
                restaurant,
                restaurantService.isSuperAdminView(userId, restaurant.getId()),
                restaurantService.isSuperAdmin(userId));
    }
}
