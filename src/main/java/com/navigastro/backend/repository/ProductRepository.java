package com.navigastro.backend.repository;

import com.navigastro.backend.entity.Product;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    List<Product> findByRestaurantIdOrderBySortOrderAsc(UUID restaurantId);

    List<Product> findByRestaurantIdAndIsActiveTrueOrderBySortOrderAsc(UUID restaurantId);

    Optional<Product> findByIdAndRestaurantId(UUID id, UUID restaurantId);
}
