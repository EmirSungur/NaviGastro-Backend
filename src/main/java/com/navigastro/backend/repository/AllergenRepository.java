package com.navigastro.backend.repository;

import com.navigastro.backend.entity.Allergen;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AllergenRepository extends JpaRepository<Allergen, UUID> {

    List<Allergen> findByRestaurantIdOrderBySortOrderAsc(UUID restaurantId);

    Optional<Allergen> findByIdAndRestaurantId(UUID id, UUID restaurantId);

    List<Allergen> findByIdInAndRestaurantId(Collection<UUID> ids, UUID restaurantId);
}
