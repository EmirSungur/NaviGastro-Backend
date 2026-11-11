package com.navigastro.backend.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/** Kodlu hataların ortak tabanı: HTTP durumu alt sınıftan, kod ve parametreler (ör. {"daysLeft": 12}) buradan gelir. */
public abstract class ApiException extends RuntimeException {

    private final ErrorCode code;
    private final Map<String, Object> params;

    protected ApiException(ErrorCode code, String message, Map<String, Object> params) {
        super(message);
        this.code = code;
        this.params = params == null ? Map.of() : params;
    }

    public abstract HttpStatus status();

    public ErrorCode code() {
        return code;
    }

    public Map<String, Object> params() {
        return params;
    }
}
