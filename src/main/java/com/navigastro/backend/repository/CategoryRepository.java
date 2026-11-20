package com.navigastro.backend.repository;

import com.navigastro.backend.entity.Category;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    /** sort_order eşitliğinde createdAt/id ile kararlı sıra. */
    @Query("select c from Category c where c.restaurantId = :restaurantId order by c.sortOrder asc, c.createdAt asc, c.id asc")
    List<Category> findByRestaurantIdOrderBySortOrderAsc(@Param("restaurantId") UUID restaurantId);

    @Query("select c from Category c where c.restaurantId = :restaurantId and c.isActive = true order by c.sortOrder asc, c.createdAt asc, c.id asc")
    List<Category> findByRestaurantIdAndIsActiveTrueOrderBySortOrderAsc(@Param("restaurantId") UUID restaurantId);

    Optional<Category> findByIdAndRestaurantId(UUID id, UUID restaurantId);
}
