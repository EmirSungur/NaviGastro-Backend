package com.navigastro.backend.repository;

import com.navigastro.backend.entity.RestaurantAdmin;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RestaurantAdminRepository extends JpaRepository<RestaurantAdmin, UUID> {

    boolean existsByUserIdAndRestaurantId(UUID userId, UUID restaurantId);

    List<RestaurantAdmin> findByUserId(UUID userId);

    List<RestaurantAdmin> findByUserIdIn(List<UUID> userIds);

    void deleteByUserId(UUID userId);

    void deleteByRestaurantId(UUID restaurantId);

    List<RestaurantAdmin> findByRestaurantIdIn(List<UUID> restaurantIds);

    @org.springframework.data.jpa.repository.Query("select a.restaurantId, count(a) from RestaurantAdmin a group by a.restaurantId")
    List<Object[]> countAdminsPerRestaurant();
}
