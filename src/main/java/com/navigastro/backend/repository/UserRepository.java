package com.navigastro.backend.repository;

import com.navigastro.backend.entity.User;
import com.navigastro.backend.entity.UserRole;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    Optional<User> findByUsername(String username);

    List<User> findAllByOrderByCreatedAtAsc();

    boolean existsByEmail(String email);

    boolean existsByUsername(String username);

    /** Hesap aktif mi ve anahtar şifre son değiştirildikten sonra mı verilmiş? */
    @Query("select count(u) > 0 from User u where u.id = :id and u.active = true and (u.passwordChangedAt is null or u.passwordChangedAt <= :issuedAt)")
    boolean isSessionValid(@Param("id") UUID id, @Param("issuedAt") java.time.Instant issuedAt);

    long countByActiveTrue();

    long countByActiveTrueAndLastLoginAtIsNull();

    long countByRoleAndActiveTrue(UserRole role);

    /** Süper admin listesi (arama, filtre, sayfalama veritabanında). Parametreler null geçilmez (has* bayrakları): Postgres'te "param is null" tip hatası verir. */
    @Query(
            """
            select u from User u
            where (:hasRole = false or u.role = :role)
              and (:hasActive = false or u.active = :active)
              and (:hasIds = false or u.id in :ids)
              and (:neverLoggedIn = false or (u.lastLoginAt is null and u.active = true))
              and (:hasQuery = false
                   or lower(u.email) like :q
                   or lower(coalesce(u.username, '')) like :q
                   or exists (select 1 from RestaurantAdmin a, Restaurant r
                              where a.userId = u.id and r.id = a.restaurantId and lower(r.name) like :q))
              and (:hasRestaurant = false
                   or exists (select 1 from RestaurantAdmin a2
                              where a2.userId = u.id and a2.restaurantId = :restaurantId))
            """)
    Page<User> search(
            @Param("hasRole") boolean hasRole,
            @Param("role") UserRole role,
            @Param("hasActive") boolean hasActive,
            @Param("active") boolean active,
            @Param("hasIds") boolean hasIds,
            @Param("ids") List<UUID> ids,
            @Param("neverLoggedIn") boolean neverLoggedIn,
            @Param("hasQuery") boolean hasQuery,
            @Param("q") String q,
            @Param("hasRestaurant") boolean hasRestaurant,
            @Param("restaurantId") UUID restaurantId,
            Pageable pageable);
}
