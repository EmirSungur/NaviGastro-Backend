package com.navigastro.backend.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.Map;

public record CategoryRequest(
        @NotEmpty Map<String, String> name,
        String imageUrl,
        Integer sortOrder,
        Boolean isActive,
        Boolean isWide,
        Boolean autoImage) {}
