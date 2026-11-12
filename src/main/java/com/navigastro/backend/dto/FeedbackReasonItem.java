package com.navigastro.backend.dto;

import jakarta.validation.constraints.Size;
import java.util.Map;

/**
 * Düşük puanda müşteriye gösterilen hazır sebep ("Yemek soğuktu"). Yönetici ayarlardan düzenler; metin çok dillidir
 * (tr zorunlu, diğer diller boşsa tr gösterilir). {@code id} değerlendirme isteğinde seçilen sebebi belirtir.
 */
public record FeedbackReasonItem(@Size(max = 40) String id, Map<String, String> name) {}
