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

    /** Kodlu iş hataları: HTTP durumunu istisna belirler, istemci kod + parametreden kendi dilinde metin üretir. */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApi(ApiException ex) {
        return build(ex.status(), ex.getMessage(), ex.code(), ex.params());
    }

    /** Spring Security'nin kendi fırlattığı kimlik hataları (bizim kodlu istisnalarımız UnauthorizedException'dır). */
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

    /** Gövdesi okunamayan istek (bozuk JSON, geçersiz karakter kodlaması): istemci hatasıdır, 500 değil 400 dönmeli. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return build(HttpStatus.BAD_REQUEST, "İstek gövdesi okunamadı", ErrorCode.VALIDATION_FAILED, Map.of());
    }

    /** Silinmiş bir görsel gibi var olmayan statik kaynak istenirse — genel handler'a düşüp 500 dönmesin diye ayrı. */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResourceFound(NoResourceFoundException ex) {
        return build(HttpStatus.NOT_FOUND, "Kaynak bulunamadı", ErrorCode.RESOURCE_NOT_FOUND, null);
    }

    /** Beklenmeyen hatalar istemciye ayrıntı sızdırmadan 500 döner; sunucu tarafında mutlaka loglanmalı. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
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
