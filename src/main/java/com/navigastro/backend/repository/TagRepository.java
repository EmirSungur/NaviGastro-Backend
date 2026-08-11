package com.navigastro.backend.repository;

import com.navigastro.backend.entity.Tag;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TagRepository extends JpaRepository<Tag, UUID> {

    List<Tag> findByRestaurantIdOrderBySortOrderAsc(UUID restaurantId);

    Optional<Tag> findByIdAndRestaurantId(UUID id, UUID restaurantId);

    List<Tag> findByIdInAndRestaurantId(Collection<UUID> ids, UUID restaurantId);
}
