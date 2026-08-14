package com.navigastro.backend.exception;

/** Kullanıcı doğrulanmış ama istenen restoranın admini değil. */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
