package com.navigastro.backend.dto;

import java.util.List;
import java.util.UUID;

public record BulkUserActionResponse(int succeeded, List<Failure> failures) {

    public record Failure(UUID userId, String email, String code) {}
}
