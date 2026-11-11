package com.navigastro.backend.exception;

import java.time.Instant;
import java.util.Map;

/**
 * Hata yanıtı. Kullanıcıya gösterilecek metni backend üretmez: istemci code ve params'tan kendi dilinde
 * metin oluşturur. (İnsan-okur Türkçe açıklama yalnızca sunucu log'una yazılır, yanıta konmaz.)
 */
public record ErrorResponse(Instant timestamp, int status, String error, String code, Map<String, Object> params) {

    public static ErrorResponse of(int status, String error, ErrorCode code, Map<String, Object> params) {
        return new ErrorResponse(Instant.now(), status, error, code.name(), params == null ? Map.of() : params);
    }
}
