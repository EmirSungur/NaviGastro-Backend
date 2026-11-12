package com.navigastro.backend.dto;

public record SuperAdminStatsResponse(
        long restaurants,
        long activeRestaurants,
        long users,
        long activeUsers,
        long products,
        long defaultPasswordAccounts,
        long restaurantsWithoutAdmin,
        long restaurantsWithoutSettings,
        long usersNeverLoggedIn) {}
