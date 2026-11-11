package com.navigastro.backend.repository;

import com.navigastro.backend.entity.Settings;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SettingsRepository extends JpaRepository<Settings, Integer> {

    Optional<Settings> findByRestaurantId(UUID restaurantId);

    java.util.List<Settings> findByRestaurantIdIn(java.util.List<UUID> restaurantIds);
}
