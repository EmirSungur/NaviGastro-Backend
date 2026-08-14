package com.navigastro.backend.controller;

import com.navigastro.backend.dto.RestaurantSummary;
import com.navigastro.backend.dto.SuperAdminUserRequest;
import com.navigastro.backend.dto.SuperAdminUserResponse;
import com.navigastro.backend.security.CurrentUser;
import com.navigastro.backend.service.SuperAdminUserService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Tüm /api/superadmin/** yolları SecurityConfig'te SUPER_ADMIN rolüne kısıtlıdır. */
@RestController
@RequestMapping("/api/superadmin")
@RequiredArgsConstructor
public class SuperAdminUserController {

    private final SuperAdminUserService superAdminUserService;

    @GetMapping("/users")
    public List<SuperAdminUserResponse> listUsers() {
        return superAdminUserService.list();
    }

    @PostMapping("/users")
    public SuperAdminUserResponse createUser(@Valid @RequestBody SuperAdminUserRequest request) {
        return superAdminUserService.create(request);
    }

    @PutMapping("/users/{userId}")
    public SuperAdminUserResponse updateUser(
            Authentication authentication,
            @PathVariable UUID userId,
            @Valid @RequestBody SuperAdminUserRequest request) {
        return superAdminUserService.update(CurrentUser.id(authentication), userId, request);
    }

    @DeleteMapping("/users/{userId}")
    public void deleteUser(Authentication authentication, @PathVariable UUID userId) {
        superAdminUserService.delete(CurrentUser.id(authentication), userId);
    }

    /** Kullanıcıya restoran atarken seçim listesini doldurmak için. */
    @GetMapping("/restaurants")
    public List<RestaurantSummary> listRestaurants() {
        return superAdminUserService.listRestaurants();
    }
}
