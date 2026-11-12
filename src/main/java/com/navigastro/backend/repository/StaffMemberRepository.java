package com.navigastro.backend.repository;

import com.navigastro.backend.entity.StaffMember;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StaffMemberRepository extends JpaRepository<StaffMember, UUID> {

    List<StaffMember> findByRestaurantIdOrderBySortOrderAsc(UUID restaurantId);

    Optional<StaffMember> findByIdAndRestaurantId(UUID id, UUID restaurantId);
}
