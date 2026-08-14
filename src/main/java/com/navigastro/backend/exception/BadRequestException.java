package com.navigastro.backend.exception;

/** Girdi biçimsel olarak geçerli ama iş kuralını ihlal ediyor — ör. başka restorana ait bir kaydın ürüne bağlanmaya çalışılması. */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
