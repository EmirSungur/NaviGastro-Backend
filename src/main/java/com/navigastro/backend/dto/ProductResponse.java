package com.navigastro.backend.dto;

import com.navigastro.backend.entity.Allergen;
import com.navigastro.backend.entity.Product;
import com.navigastro.backend.entity.Tag;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ProductResponse(
        UUID id,
        UUID categoryId,
        Map<String, String> name,
        Map<String, String> description,
        Map<String, String> ingredients,
        BigDecimal price,
        BigDecimal discountPrice,
        String imageUrl,
        List<String> galleryUrls,
        List<UUID> allergenIds,
        List<UUID> tagIds,
        boolean isActive,
        int sortOrder,
        Integer calories,
        BigDecimal proteinG,
        BigDecimal carbsG,
        BigDecimal fatG,
        Instant createdAt,
        Instant updatedAt) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getCategory() != null ? product.getCategory().getId() : null,
                product.getName(),
                product.getDescription(),
                product.getIngredients(),
                product.getPrice(),
                product.getDiscountPrice(),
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
