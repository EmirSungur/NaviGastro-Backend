package com.navigastro.backend.dto;

import jakarta.validation.constraints.NotBlank;

/** slug boşsa restoran adından üretilir. */
public record SuperAdminRestaurantRequest(@NotBlank String name, String slug) {}
