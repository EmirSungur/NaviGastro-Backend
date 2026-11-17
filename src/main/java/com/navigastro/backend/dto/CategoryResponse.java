package com.navigastro.backend.dto;

import org.jspecify.annotations.Nullable;
import com.navigastro.backend.entity.Category;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record CategoryResponse(
        UUID id,
        Map<String, String> name,
        @Nullable String imageUrl,
        int sortOrder,
        boolean isActive,
        boolean isWide,
        boolean autoImage,
        Instant createdAt) {

    public static CategoryResponse from(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getImageUrl(),
                category.getSortOrder(),
                category.getIsActive(),
                category.getIsWide(),
                Boolean.TRUE.equals(category.getAutoImage()),
                category.getCreatedAt());
    }
}
