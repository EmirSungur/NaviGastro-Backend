package com.navigastro.backend.repository;

import com.navigastro.backend.entity.Product;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    /** allergens/tags tek sorguda: N+1 ve LazyInitializationException'ı önler. */
    @EntityGraph(attributePaths = {"allergens", "tags"})
    @Query("select p from Product p where p.restaurantId = :restaurantId order by p.sortOrder asc, p.createdAt asc, p.id asc")
    List<Product> findByRestaurantIdOrderBySortOrderAsc(@Param("restaurantId") UUID restaurantId);

    /** sort_order eşitliğinde createdAt/id ile kararlı sıra: UPDATE sonrası ürün kaymasın. */
    @EntityGraph(attributePaths = {"allergens", "tags"})
    @Query("select p from Product p where p.restaurantId = :restaurantId and p.isActive = true order by p.sortOrder asc, p.createdAt asc, p.id asc")
    List<Product> findByRestaurantIdAndIsActiveTrueOrderBySortOrderAsc(@Param("restaurantId") UUID restaurantId);

    @org.springframework.data.jpa.repository.Query("select p.restaurantId, count(p) from Product p group by p.restaurantId")
    List<Object[]> countProductsPerRestaurant();

    Optional<Product> findByIdAndRestaurantId(UUID id, UUID restaurantId);
}
