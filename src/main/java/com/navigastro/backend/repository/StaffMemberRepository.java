package com.navigastro.backend.repository;

import com.navigastro.backend.entity.StaffMember;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StaffMemberRepository extends JpaRepository<StaffMember, UUID> {

    /** sort_order eşitliğinde createdAt/id ile kararlı sıra. */
    @Query("select s from StaffMember s where s.restaurantId = :restaurantId order by s.sortOrder asc, s.createdAt asc, s.id asc")
    List<StaffMember> findByRestaurantIdOrderBySortOrderAsc(@Param("restaurantId") UUID restaurantId);

    Optional<StaffMember> findByIdAndRestaurantId(UUID id, UUID restaurantId);
}
