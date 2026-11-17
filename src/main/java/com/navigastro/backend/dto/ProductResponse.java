package com.navigastro.backend.dto;

import org.jspecify.annotations.Nullable;
import com.navigastro.backend.entity.Allergen;
import com.navigastro.backend.entity.Category;
import com.navigastro.backend.entity.Product;
import com.navigastro.backend.entity.Tag;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ProductResponse(
        UUID id,
        List<UUID> categoryIds,
        @Nullable UUID primaryCategoryId,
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

    /** Ana kategori: kayıtlı olan, yoksa (ör. ana kategori silinmişse) sırası en önde olan kategori. */
    private static @Nullable UUID effectivePrimary(Product product) {
        return product.getCategories().stream()
                .filter(c -> c.getId().equals(product.getPrimaryCategoryId()))
                .findFirst()
                .or(() -> product.getCategories().stream()
                        .min(Comparator.comparing(Category::getSortOrder).thenComparing(Category::getId)))
                .map(Category::getId)
                .orElse(null);
    }

    /** Kategori kimlikleri: ana kategori başta, kalanlar kategori sırasına göre. */
    private static List<UUID> orderedCategoryIds(Product product, @Nullable UUID primary) {
        return product.getCategories().stream()
                .sorted(Comparator.<Category, Boolean>comparing(c -> !c.getId().equals(primary))
                        .thenComparing(Category::getSortOrder)
                        .thenComparing(Category::getId))
                .map(Category::getId)
                .toList();
    }

    public static ProductResponse from(Product product) {
        UUID primary = effectivePrimary(product);
        return new ProductResponse(
                product.getId(),
                orderedCategoryIds(product, primary),
                primary,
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
