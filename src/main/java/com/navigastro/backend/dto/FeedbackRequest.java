package com.navigastro.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * Müşteri değerlendirmesi. Üç puandan biri 2 ve altındaysa sebep zorunludur: en az bir hazır sebep ({@code reasons}) ya da
 * yazılı not ({@code comment}). Kural serviste uygulanır çünkü kendi hata koduyla döner.
 */
public record FeedbackRequest(
        @NotBlank @Size(max = 20) @Pattern(regexp = "^[\\p{L}\\p{N} .\\-/]+$") String tableNumber,
        UUID staffId,
        @NotNull @Min(1) @Max(5) Integer serviceRating,
        @NotNull @Min(1) @Max(5) Integer foodRating,
        @NotNull @Min(1) @Max(5) Integer speedRating,
        @Size(max = 1000) String comment,
        @Size(max = 12) List<@Size(max = 40) String> reasons) {}
