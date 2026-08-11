package com.navigastro.backend.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.Map;

public record TagRequest(
        @NotEmpty Map<String, String> name, String emoji, String color, Boolean isQuickFilter, Integer sortOrder) {}
