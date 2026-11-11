package com.navigastro.backend.dto;

import jakarta.validation.constraints.NotBlank;

/** slug boş bırakılırsa rastgele "xxxx-xxxx" üretilir. */
public record SuperAdminRestaurantRequest(@NotBlank String name, String slug) {}
