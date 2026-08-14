package com.navigastro.backend.repository;

import com.navigastro.backend.entity.User;
import com.navigastro.backend.entity.UserRole;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    Optional<User> findByUsername(String username);

    List<User> findAllByOrderByCreatedAtAsc();

    boolean existsByEmail(String email);

    boolean existsByUsername(String username);

    long countByRole(UserRole role);
}
