package com.navigastro.backend.controller;

import com.navigastro.backend.dto.RestaurantSummary;
import com.navigastro.backend.security.CurrentUser;
import com.navigastro.backend.service.RestaurantService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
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
}
