package com.navigastro.backend.dto;

import org.jspecify.annotations.Nullable;
import java.util.UUID;

public record UserRef(UUID id, String email, @Nullable String username, boolean active) {}
