package com.navigastro.backend.dto;

import com.navigastro.backend.entity.Restaurant;
import java.util.UUID;

public record RestaurantSummary(UUID id, String slug, String name) {

    public static RestaurantSummary from(Restaurant restaurant) {
        return new RestaurantSummary(restaurant.getId(), restaurant.getSlug(), restaurant.getName());
    }
}
