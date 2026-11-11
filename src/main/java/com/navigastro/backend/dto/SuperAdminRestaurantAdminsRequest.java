package com.navigastro.backend.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

/** Restoranın yöneticilerini verilen listeyle birebir eşitler. */
public record SuperAdminRestaurantAdminsRequest(@NotNull List<UUID> userIds) {}
