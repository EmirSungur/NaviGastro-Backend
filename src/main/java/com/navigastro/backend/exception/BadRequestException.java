package com.navigastro.backend.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/** Girdi biçimsel olarak geçerli ama iş kuralını ihlal ediyor. */
public class BadRequestException extends ApiException {

    public BadRequestException(ErrorCode code, String message) {
        super(code, message, null);
    }

    public BadRequestException(ErrorCode code, String message, Map<String, Object> params) {
        super(code, message, params);
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.BAD_REQUEST;
    }
}
