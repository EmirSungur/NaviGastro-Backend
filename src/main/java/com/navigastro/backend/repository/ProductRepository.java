package com.navigastro.backend.repository;

import com.navigastro.backend.entity.Product;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    /** allergens/tags tek sorguda: N+1 ve LazyInitializationException'ı önler. */
    @EntityGraph(attributePaths = {"allergens", "tags"})
    List<Product> findByRestaurantIdOrderBySortOrderAsc(UUID restaurantId);

    @EntityGraph(attributePaths = {"allergens", "tags"})
    List<Product> findByRestaurantIdAndIsActiveTrueOrderBySortOrderAsc(UUID restaurantId);

    @org.springframework.data.jpa.repository.Query("select p.restaurantId, count(p) from Product p group by p.restaurantId")
    List<Object[]> countProductsPerRestaurant();

    Optional<Product> findByIdAndRestaurantId(UUID id, UUID restaurantId);
}
