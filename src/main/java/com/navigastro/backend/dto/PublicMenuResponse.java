package com.navigastro.backend.dto;

import java.util.List;

/** get_public_menu() RPC'sinin Java karşılığı — reason: "not_found" | "invalid_token". */
public record PublicMenuResponse(
        boolean ok,
        String reason,
        SettingsPublicResponse settings,
        List<CategoryResponse> categories,
        List<ProductResponse> products,
        List<AllergenResponse> allergens,
        List<TagResponse> tags) {

    public static PublicMenuResponse failure(String reason) {
        return new PublicMenuResponse(false, reason, null, null, null, null, null);
    }
}
