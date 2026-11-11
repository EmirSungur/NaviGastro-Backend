package com.navigastro.backend.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/** Kullanıcı doğrulanmış ama bu işlem için yetkisi yok. */
public class ForbiddenException extends ApiException {

    public ForbiddenException(ErrorCode code, String message) {
        super(code, message, null);
    }

    public ForbiddenException(ErrorCode code, String message, Map<String, Object> params) {
        super(code, message, params);
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.FORBIDDEN;
    }
}
