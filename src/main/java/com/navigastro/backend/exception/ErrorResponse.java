package com.navigastro.backend.exception;

import java.time.Instant;
import java.util.Map;

/** Hata yanıtı: metin yok, istemci code + params'tan kendi dilinde üretir. */
public record ErrorResponse(Instant timestamp, int status, String error, String code, Map<String, Object> params) {

    public static ErrorResponse of(int status, String error, ErrorCode code, Map<String, Object> params) {
        return new ErrorResponse(Instant.now(), status, error, code.name(), params == null ? Map.of() : params);
    }
}
