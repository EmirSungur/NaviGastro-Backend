package com.navigastro.backend.dto;

import org.jspecify.annotations.Nullable;
import com.navigastro.backend.entity.Allergen;
import com.navigastro.backend.entity.Category;
import com.navigastro.backend.entity.Product;
import com.navigastro.backend.entity.Tag;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ProductResponse(
        UUID id,
        List<UUID> categoryIds,
        Map<String, String> name,
        @Nullable Map<String, String> description,
        @Nullable Map<String, String> ingredients,
        BigDecimal price,
        @Nullable BigDecimal discountPrice,
        boolean isSoldOut,
        @Nullable BigDecimal timedPrice,
        @Nullable String timedStart,
        @Nullable String timedEnd,
        @Nullable String imageUrl,
        List<String> galleryUrls,
        List<UUID> allergenIds,
        List<UUID> tagIds,
        boolean isActive,
        int sortOrder,
        @Nullable Integer calories,
        @Nullable BigDecimal proteinG,
        @Nullable BigDecimal carbsG,
        @Nullable BigDecimal fatG,
        Instant createdAt,
        Instant updatedAt) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getCategories().stream().map(Category::getId).toList(),
                product.getName(),
                product.getDescription(),
                product.getIngredients(),
                product.getPrice(),
                product.getDiscountPrice(),
                Boolean.TRUE.equals(product.getIsSoldOut()),
                product.getTimedPrice(),
                product.getTimedStart() != null ? product.getTimedStart().toString() : null,
                product.getTimedEnd() != null ? product.getTimedEnd().toString() : null,
                product.getImageUrl(),
                product.getGalleryUrls(),
                product.getAllergens().stream().map(Allergen::getId).toList(),
                product.getTags().stream().map(Tag::getId).toList(),
                product.getIsActive(),
                product.getSortOrder(),
                product.getCalories(),
                product.getProteinG(),
                product.getCarbsG(),
                product.getFatG(),
                product.getCreatedAt(),
                product.getUpdatedAt());
    }
}
