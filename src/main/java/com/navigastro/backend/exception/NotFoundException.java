package com.navigastro.backend.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/** İstenen kayıt bulunamadı. */
public class NotFoundException extends ApiException {

    public NotFoundException(ErrorCode code, String message) {
        super(code, message, null);
    }

    public NotFoundException(ErrorCode code, String message, Map<String, Object> params) {
        super(code, message, params);
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.NOT_FOUND;
    }
}
