package com.navigastro.backend.exception;

import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApi(ApiException ex) {
        return build(ex.status(), ex.getMessage(), ex.code(), ex.params());
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleBadCredentials(BadCredentialsException ex) {
        return build(HttpStatus.UNAUTHORIZED, ex.getMessage(), ErrorCode.INVALID_CREDENTIALS, null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        var first = ex.getBindingResult().getFieldErrors().stream().findFirst();
        String message = first.map(fe -> fe.getField() + ": " + fe.getDefaultMessage()).orElse("Geçersiz istek");
        Map<String, Object> params = first.<Map<String, Object>>map(fe -> Map.of("field", fe.getField()))
                .orElse(Map.of());
        return build(HttpStatus.BAD_REQUEST, message, ErrorCode.VALIDATION_FAILED, params);
    }

    /** Okunamayan gövde (bozuk JSON): 500 değil 400. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return build(HttpStatus.BAD_REQUEST, "İstek gövdesi okunamadı", ErrorCode.VALIDATION_FAILED, Map.of());
    }

    /** Var olmayan statik kaynak (ör. silinmiş görsel): 500 yerine 404. */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResourceFound(NoResourceFoundException ex) {
        return build(HttpStatus.NOT_FOUND, "Kaynak bulunamadı", ErrorCode.RESOURCE_NOT_FOUND, null);
    }

    /** Beklenmeyen hatada ayrıntı sızdırma, sunucuda logla. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
        // Yanlış içerik türü (415), desteklenmeyen yöntem (405), eksik parametre (400) gibi istemci hataları 500 olmamalı.
        if (ex instanceof org.springframework.web.ErrorResponse er
                && HttpStatus.resolve(er.getStatusCode().value()) instanceof HttpStatus status
                && status.is4xxClientError()) {
            return build(status, status.getReasonPhrase(), ErrorCode.VALIDATION_FAILED, Map.of());
        }
        log.error("Beklenmeyen hata", ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Beklenmeyen bir hata oluştu", ErrorCode.INTERNAL_ERROR, null);
    }

    private ResponseEntity<ErrorResponse> build(
            HttpStatus status, String message, ErrorCode code, Map<String, Object> params) {
        log.debug("{} {} -> {}", status.value(), code, message);
        return ResponseEntity.status(status)
                .body(ErrorResponse.of(status.value(), status.getReasonPhrase(), code, params));
    }
}
