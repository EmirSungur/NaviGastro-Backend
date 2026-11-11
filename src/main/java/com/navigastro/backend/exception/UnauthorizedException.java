package com.navigastro.backend.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/** Kimlik bilgileri hatalı. */
public class UnauthorizedException extends ApiException {

    public UnauthorizedException(ErrorCode code, String message) {
        super(code, message, null);
    }

    public UnauthorizedException(ErrorCode code, String message, Map<String, Object> params) {
        super(code, message, params);
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.UNAUTHORIZED;
    }
}
