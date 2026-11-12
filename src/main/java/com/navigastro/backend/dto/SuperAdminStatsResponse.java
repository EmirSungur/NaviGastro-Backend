package com.navigastro.backend.dto;

/**
 * Süper admin özet kartları. restaurantsWithoutAdmin / restaurantsWithoutSettings / usersNeverLoggedIn
 * "dikkat gerektirenler" şeridini besler.
 */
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
