package com.navigastro.backend.dto;

import org.jspecify.annotations.Nullable;
import java.util.List;

/** Müşteri menüsü cevabı — reason: "not_found" | "invalid_token" | "inactive". */
public record PublicMenuResponse(
        boolean ok,
        @Nullable String reason,
        @Nullable SettingsPublicResponse settings,
        @Nullable List<CategoryResponse> categories,
        @Nullable List<ProductResponse> products,
        @Nullable List<AllergenResponse> allergens,
        @Nullable List<TagResponse> tags,
        @Nullable List<StaffResponse> staff) {

    public static PublicMenuResponse failure(String reason) {
        return new PublicMenuResponse(false, reason, null, null, null, null, null, null);
    }
}
