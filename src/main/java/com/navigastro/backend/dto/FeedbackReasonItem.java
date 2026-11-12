package com.navigastro.backend.dto;

import jakarta.validation.constraints.Size;
import java.util.Map;

/** Düşük puanda gösterilen hazır sebep. category: service | food | speed; müşteri yalnızca düşük puan verdiği alanın sebeplerini görür. */
public record FeedbackReasonItem(@Size(max = 40) String id, Map<String, String> name, @Size(max = 10) String category) {}
