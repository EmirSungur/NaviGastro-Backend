package com.navigastro.backend.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ProductRequest(
        List<UUID> categoryIds,
        UUID primaryCategoryId,
        @NotEmpty Map<String, String> name,
        Map<String, String> description,
        Map<String, String> ingredients,
        @NotNull BigDecimal price,
        BigDecimal discountPrice,
        Boolean isSoldOut,
        BigDecimal timedPrice,
        String timedStart,
        String timedEnd,
        String imageUrl,
        List<String> galleryUrls,
        List<UUID> allergenIds,
        List<UUID> tagIds,
        Boolean isActive,
        Integer sortOrder,
        Integer calories,
        BigDecimal proteinG,
        BigDecimal carbsG,
        BigDecimal fatG) {}
