package com.navigastro.backend.repository;

import com.navigastro.backend.entity.Product;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    /**
     * Listeleme sorgularında alerjen ve etiketler tek seferde çekilir. Aksi halde
     * her ürün için ayrı sorgu atılır (N+1) ve ürünler DTO'ya çevrilirken oturum
     * kapalıysa LazyInitializationException alınır.
     */
    @EntityGraph(attributePaths = {"allergens", "tags"})
    List<Product> findByRestaurantIdOrderBySortOrderAsc(UUID restaurantId);

    @EntityGraph(attributePaths = {"allergens", "tags"})
    List<Product> findByRestaurantIdAndIsActiveTrueOrderBySortOrderAsc(UUID restaurantId);

    Optional<Product> findByIdAndRestaurantId(UUID id, UUID restaurantId);
}
