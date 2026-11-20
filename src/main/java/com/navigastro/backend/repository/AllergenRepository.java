package com.navigastro.backend.repository;

import com.navigastro.backend.entity.Allergen;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AllergenRepository extends JpaRepository<Allergen, UUID> {

    /** sort_order eşitliğinde createdAt/id ile kararlı sıra. */
    @Query("select a from Allergen a where a.restaurantId = :restaurantId order by a.sortOrder asc, a.createdAt asc, a.id asc")
    List<Allergen> findByRestaurantIdOrderBySortOrderAsc(@Param("restaurantId") UUID restaurantId);

    Optional<Allergen> findByIdAndRestaurantId(UUID id, UUID restaurantId);

    List<Allergen> findByIdInAndRestaurantId(Collection<UUID> ids, UUID restaurantId);
}
