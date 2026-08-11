package com.navigastro.backend.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.Map;

public record AllergenRequest(@NotEmpty Map<String, String> name, String color, Integer sortOrder) {}
