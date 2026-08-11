package com.navigastro.backend.repository;

import com.navigastro.backend.entity.Category;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    List<Category> findByRestaurantIdOrderBySortOrderAsc(UUID restaurantId);

    List<Category> findByRestaurantIdAndIsActiveTrueOrderBySortOrderAsc(UUID restaurantId);

    Optional<Category> findByIdAndRestaurantId(UUID id, UUID restaurantId);
}
