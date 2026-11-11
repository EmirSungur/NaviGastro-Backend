package com.navigastro.backend.dto;

import org.jspecify.annotations.Nullable;
import java.util.UUID;

/** Restoran kartında ve yönetici seçim listesinde kullanılan kısa kullanıcı bilgisi. */
public record UserRef(UUID id, String email, @Nullable String username, boolean active) {}
