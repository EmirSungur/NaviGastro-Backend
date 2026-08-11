package com.navigastro.backend.exception;

/**
 * Girdi biçimsel olarak geçerli ama iş kuralını ihlal ediyor — örn. başka bir
 * restorana ait bir alerjen/etiket/kategori bir ürüne bağlanmaya çalışılıyor.
 * Eski şemada bunu veritabanı trigger'ları (check_product_allergen_ids vb.)
 * yapıyordu; artık ProductService bu kontrolü burada yapar.
 */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
