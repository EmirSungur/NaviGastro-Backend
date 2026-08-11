package com.navigastro.backend.exception;

/**
 * Kullanıcı doğrulanmış ama istenen restoranın admini değil — eski Supabase
 * şemasındaki is_admin_of() RLS kontrolünün servis katmanındaki karşılığı bu
 * exception'ı fırlatır.
 */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
