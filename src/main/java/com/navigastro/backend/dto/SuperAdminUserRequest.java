package com.navigastro.backend.dto;

import com.navigastro.backend.entity.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

/**
 * Kullanıcı oluşturma/düzenleme isteği.
 *
 * @param password oluştururken zorunlu; düzenlerken boş bırakılırsa mevcut şifre korunur
 * @param restaurantIds kullanıcının yöneteceği restoranlar; boş liste tüm yetkileri kaldırır
 */
public record SuperAdminUserRequest(
        @NotBlank @Email String email,
        String username,
        String password,
        @NotNull UserRole role,
        List<UUID> restaurantIds) {}
