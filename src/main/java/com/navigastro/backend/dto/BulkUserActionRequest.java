package com.navigastro.backend.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

/** Birden fazla kullanıcıya aynı işlem. restaurantId yalnızca ADD_RESTAURANT için gerekir. */
public record BulkUserActionRequest(@NotEmpty List<UUID> userIds, @NotNull BulkAction action, UUID restaurantId) {

    public enum BulkAction {
        ENABLE,
        DISABLE,
        ADD_RESTAURANT
    }
}
