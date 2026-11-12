package com.navigastro.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StaffRequest(@NotBlank @Size(max = 120) String fullName, @Size(max = 2048) String photoUrl) {}
