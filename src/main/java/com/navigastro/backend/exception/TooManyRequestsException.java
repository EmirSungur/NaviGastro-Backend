package com.navigastro.backend.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/** Çok fazla istek / deneme. */
public class TooManyRequestsException extends ApiException {

    public TooManyRequestsException(ErrorCode code, String message) {
        super(code, message, null);
    }

    public TooManyRequestsException(ErrorCode code, String message, Map<String, Object> params) {
        super(code, message, params);
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.TOO_MANY_REQUESTS;
    }
}
