package com.navigastro.backend.dto;

import com.navigastro.backend.entity.Allergen;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record AllergenResponse(UUID id, Map<String, String> name, String color, int sortOrder, Instant createdAt) {

    public static AllergenResponse from(Allergen allergen) {
        return new AllergenResponse(
                allergen.getId(), allergen.getName(), allergen.getColor(), allergen.getSortOrder(), allergen.getCreatedAt());
    }
}
