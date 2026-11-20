package com.navigastro.backend.repository;

import com.navigastro.backend.entity.Tag;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TagRepository extends JpaRepository<Tag, UUID> {

    /** sort_order eşitliğinde createdAt/id ile kararlı sıra. */
    @Query("select t from Tag t where t.restaurantId = :restaurantId order by t.sortOrder asc, t.createdAt asc, t.id asc")
    List<Tag> findByRestaurantIdOrderBySortOrderAsc(@Param("restaurantId") UUID restaurantId);

    Optional<Tag> findByIdAndRestaurantId(UUID id, UUID restaurantId);

    List<Tag> findByIdInAndRestaurantId(Collection<UUID> ids, UUID restaurantId);
}
