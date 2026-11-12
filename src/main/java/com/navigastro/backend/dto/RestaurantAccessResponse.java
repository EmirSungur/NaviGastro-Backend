package com.navigastro.backend.dto;

import com.navigastro.backend.entity.Restaurant;
import java.util.UUID;

/** superAdminView: süper admin başkasının restoranında (düzenleme varsayılan kapalı). superAdmin: kullanıcı süper admin (yönetici olsa bile), üst şerit görünür. */
public record RestaurantAccessResponse(UUID id, String slug, String name, boolean superAdminView, boolean superAdmin) {

    public static RestaurantAccessResponse from(Restaurant restaurant, boolean superAdminView, boolean superAdmin) {
        return new RestaurantAccessResponse(
                restaurant.getId(), restaurant.getSlug(), restaurant.getName(), superAdminView, superAdmin);
    }
}
