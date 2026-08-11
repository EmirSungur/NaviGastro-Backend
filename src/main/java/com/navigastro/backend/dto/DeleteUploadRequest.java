package com.navigastro.backend.dto;

import jakarta.validation.constraints.NotBlank;

public record DeleteUploadRequest(@NotBlank String url) {}
