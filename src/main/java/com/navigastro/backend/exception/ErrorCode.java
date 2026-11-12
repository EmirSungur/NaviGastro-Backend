package com.navigastro.backend.exception;

/**
 * İstemciye dönen makine-okur hata kodları. Kullanıcıya gösterilecek metni (ve çevirisini) frontend üretir;
 * backend'deki Türkçe "message" yalnızca log ve geriye dönük uyumluluk içindir.
 */
public enum ErrorCode {
    // Bulunamadı
    ALLERGEN_NOT_FOUND,
    CATEGORY_NOT_FOUND,
    PRODUCT_NOT_FOUND,
    TAG_NOT_FOUND,
    RESTAURANT_NOT_FOUND,
    USER_NOT_FOUND,
    RESOURCE_NOT_FOUND,
    SELECTED_USER_NOT_FOUND,
    SELECTED_RESTAURANT_NOT_FOUND,

    // Kimlik / yetki
    INVALID_CREDENTIALS,
    WRONG_PASSWORD,
    ACCOUNT_DISABLED,
    TOO_MANY_LOGIN_ATTEMPTS,
    NOT_RESTAURANT_ADMIN,

    // Yükleme
    UPLOAD_INVALID_CONTEXT,
    UPLOAD_EMPTY,
    UPLOAD_TOO_LARGE,
    UPLOAD_NOT_IMAGE,
    UPLOAD_INVALID_PATH,

    // Ürün bağlantıları
    INVALID_CATEGORY,
    INVALID_ALLERGENS,
    INVALID_TAGS,

    // QR
    QR_REGENERATE_LIMIT,

    // Süper admin: restoran
    SLUG_TAKEN,
    SLUG_INVALID,
    SLUG_RESERVED,
    DELETE_CONFIRM_MISMATCH,

    // Süper admin: kullanıcı
    PASSWORD_REQUIRED,
    PASSWORD_TOO_SHORT,
    EMAIL_TAKEN,
    USERNAME_TAKEN,
    CANNOT_REMOVE_OWN_SUPER_ADMIN,
    CANNOT_DISABLE_SELF,
    CANNOT_DELETE_SELF,
    LAST_SUPER_ADMIN_DEMOTE,
    LAST_SUPER_ADMIN_DISABLE,
    SUPER_ADMIN_NOT_DELETABLE,

    // Genel
    VALIDATION_FAILED,
    INTERNAL_ERROR
}
