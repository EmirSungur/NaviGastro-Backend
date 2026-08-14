package com.navigastro.backend.dto;

import com.navigastro.backend.entity.UserRole;
import java.util.UUID;

/** role, frontend'in girişten sonra hangi panele yönlendireceğini bilmesi için döner. */
public record LoginResponse(String token, UUID userId, String email, UserRole role) {}
