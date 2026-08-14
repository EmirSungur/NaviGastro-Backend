package com.navigastro.backend.service;

import com.navigastro.backend.dto.RestaurantSummary;
import com.navigastro.backend.dto.SuperAdminUserRequest;
import com.navigastro.backend.dto.SuperAdminUserResponse;
import com.navigastro.backend.entity.Restaurant;
import com.navigastro.backend.entity.RestaurantAdmin;
import com.navigastro.backend.entity.User;
import com.navigastro.backend.entity.UserRole;
import com.navigastro.backend.exception.BadRequestException;
import com.navigastro.backend.exception.NotFoundException;
import com.navigastro.backend.repository.RestaurantAdminRepository;
import com.navigastro.backend.repository.RestaurantRepository;
import com.navigastro.backend.repository.UserRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Süper admin panelinin iş mantığı: platform sahibinin kullanıcıları yönetmesi.
 *
 * <p>Rol kontrolü (yalnızca SUPER_ADMIN çağırabilir) SecurityConfig'te yapılır; burada
 * kalan iş, kendini kilitlemeye karşı korumak ve veri tutarlılığını sağlamaktır.
 */
@Service
@RequiredArgsConstructor
public class SuperAdminUserService {

    private final UserRepository userRepository;
    private final RestaurantRepository restaurantRepository;
    private final RestaurantAdminRepository restaurantAdminRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public List<SuperAdminUserResponse> list() {
        List<User> users = userRepository.findAllByOrderByCreatedAtAsc();
        if (users.isEmpty()) {
            return List.of();
        }

        // Kullanıcı başına ayrı sorgu atmamak için üyelikleri ve restoranları toplu çek.
        List<UUID> userIds = users.stream().map(User::getId).toList();
        List<RestaurantAdmin> memberships = restaurantAdminRepository.findByUserIdIn(userIds);

        Map<UUID, Restaurant> restaurantsById = restaurantRepository
                .findAllById(memberships.stream().map(RestaurantAdmin::getRestaurantId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(Restaurant::getId, r -> r));

        Map<UUID, List<RestaurantSummary>> byUser = new LinkedHashMap<>();
        for (RestaurantAdmin m : memberships) {
            Restaurant restaurant = restaurantsById.get(m.getRestaurantId());
            if (restaurant != null) {
                byUser.computeIfAbsent(m.getUserId(), k -> new ArrayList<>())
                        .add(RestaurantSummary.from(restaurant));
            }
        }

        return users.stream()
                .map(u -> toResponse(u, byUser.getOrDefault(u.getId(), List.of())))
                .toList();
    }

    @Transactional
    public SuperAdminUserResponse create(SuperAdminUserRequest request) {
        String email = normalizeEmail(request.email());
        String username = normalizeUsername(request.username());

        if (request.password() == null || request.password().isBlank()) {
            throw new BadRequestException("Yeni kullanıcı için şifre zorunludur");
        }
        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException("Bu e-posta zaten kullanılıyor: " + email);
        }
        if (username != null && userRepository.existsByUsername(username)) {
            throw new BadRequestException("Bu kullanıcı adı zaten kullanılıyor: " + username);
        }

        User user = new User();
        user.setEmail(email);
        user.setUsername(username);
        user.setRole(request.role());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        userRepository.save(user);

        List<RestaurantSummary> restaurants = replaceMemberships(user.getId(), request.restaurantIds());
        return toResponse(user, restaurants);
    }

    @Transactional
    public SuperAdminUserResponse update(UUID actingUserId, UUID targetUserId, SuperAdminUserRequest request) {
        User user = userRepository
                .findById(targetUserId)
                .orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı: " + targetUserId));

        String email = normalizeEmail(request.email());
        String username = normalizeUsername(request.username());

        if (!email.equals(user.getEmail()) && userRepository.existsByEmail(email)) {
            throw new BadRequestException("Bu e-posta zaten kullanılıyor: " + email);
        }
        if (username != null
                && !username.equals(user.getUsername())
                && userRepository.existsByUsername(username)) {
            throw new BadRequestException("Bu kullanıcı adı zaten kullanılıyor: " + username);
        }

        // Kendini kilitleme koruması: son süper admin yetkisini kaybederse panele
        // bir daha kimse giremez ve rolü ancak veritabanından elle geri verilebilir.
        if (user.getRole() == UserRole.SUPER_ADMIN && request.role() != UserRole.SUPER_ADMIN) {
            if (Objects.equals(actingUserId, targetUserId)) {
                throw new BadRequestException("Kendi süper admin yetkinizi kaldıramazsınız");
            }
            requireAnotherSuperAdminExists("Son süper admin hesabının yetkisi kaldırılamaz");
        }

        user.setEmail(email);
        user.setUsername(username);
        user.setRole(request.role());
        if (request.password() != null && !request.password().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
        }
        userRepository.save(user);

        List<RestaurantSummary> restaurants = replaceMemberships(user.getId(), request.restaurantIds());
        return toResponse(user, restaurants);
    }

    @Transactional
    public void delete(UUID actingUserId, UUID targetUserId) {
        User user = userRepository
                .findById(targetUserId)
                .orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı: " + targetUserId));

        if (Objects.equals(actingUserId, targetUserId)) {
            throw new BadRequestException("Kendi hesabınızı silemezsiniz");
        }
        if (user.getRole() == UserRole.SUPER_ADMIN) {
            requireAnotherSuperAdminExists("Son süper admin hesabı silinemez");
        }

        restaurantAdminRepository.deleteByUserId(targetUserId);
        userRepository.delete(user);
    }

    /** Panelde restoran seçimi için kullanılır. */
    @Transactional(readOnly = true)
    public List<RestaurantSummary> listRestaurants() {
        return restaurantRepository.findAll().stream()
                .map(RestaurantSummary::from)
                .sorted((a, b) -> a.name().compareToIgnoreCase(b.name()))
                .toList();
    }

    /** Kullanıcının restoran yetkilerini istenen listeyle birebir eşitler. */
    private List<RestaurantSummary> replaceMemberships(UUID userId, List<UUID> restaurantIds) {
        restaurantAdminRepository.deleteByUserId(userId);
        if (restaurantIds == null || restaurantIds.isEmpty()) {
            return List.of();
        }

        List<UUID> distinctIds = restaurantIds.stream().distinct().toList();
        List<Restaurant> restaurants = restaurantRepository.findAllById(distinctIds);
        if (restaurants.size() != distinctIds.size()) {
            throw new BadRequestException("Seçilen restoranlardan biri bulunamadı");
        }

        for (Restaurant restaurant : restaurants) {
            RestaurantAdmin membership = new RestaurantAdmin();
            membership.setUserId(userId);
            membership.setRestaurantId(restaurant.getId());
            restaurantAdminRepository.save(membership);
        }
        return restaurants.stream().map(RestaurantSummary::from).toList();
    }

    private void requireAnotherSuperAdminExists(String message) {
        if (userRepository.countByRole(UserRole.SUPER_ADMIN) <= 1) {
            throw new BadRequestException(message);
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }

    /** Boş bırakılan kullanıcı adı null olarak saklanır — "" değerleri unique kısıtını çakıştırır. */
    private String normalizeUsername(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        return username.trim();
    }

    private SuperAdminUserResponse toResponse(User user, List<RestaurantSummary> restaurants) {
        return new SuperAdminUserResponse(
                user.getId(),
                user.getEmail(),
                user.getUsername(),
                user.getRole(),
                user.getCreatedAt(),
                restaurants);
    }
}
