package com.navigastro.backend.service;

import com.navigastro.backend.config.AppLimits;
import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.config.SeedAccounts;
import com.navigastro.backend.dto.PageResponse;
import com.navigastro.backend.dto.RestaurantSummary;
import com.navigastro.backend.dto.SuperAdminUserRequest;
import com.navigastro.backend.dto.SuperAdminUserResponse;
import com.navigastro.backend.dto.UserRef;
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
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Süper admin iş mantığı. Rol kontrolü SecurityConfig'te; burada kendini kilitlemeye karşı koruma ve tutarlılık. */
@Service
@RequiredArgsConstructor
public class SuperAdminUserService {

    private static final int MAX_PAGE_SIZE = 100;
    /** V1__initial_schema.sql'deki users_username_format kısıtıyla aynı. */
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_.]{3,32}$");

    private final UserRepository userRepository;
    private final RestaurantRepository restaurantRepository;
    private final RestaurantAdminRepository restaurantAdminRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppLimits limits;

    /** sort: createdAt | lastLogin | email; status: active | inactive | boş. */
    @Transactional(readOnly = true)
    public PageResponse<SuperAdminUserResponse> list(
            int page,
            int size,
            String query,
            UserRole role,
            UUID restaurantId,
            String status,
            String flag,
            String sort,
            boolean descending) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);

        String property =
                switch (sort == null ? "" : sort) {
                    case "email" -> "email";
                    case "lastLogin" -> "lastLoginAt";
                    default -> "createdAt";
                };
        Sort.Order order = descending ? Sort.Order.desc(property) : Sort.Order.asc(property);
        // Hiç giriş yapmayanlar (null) her iki yönde de sonda.
        Sort sorting = Sort.by(order.nullsLast(), Sort.Order.asc("email"));

        boolean hasQuery = query != null && !query.isBlank();
        String like = hasQuery ? "%" + escapeLike(query.trim().toLowerCase(Locale.ROOT)) + "%" : "%";

        // bcrypt veritabanında karşılaştırılamaz: varsayılan şifreli hesap kimlikleri burada bulunur.
        boolean hasIds = "defaultPassword".equals(flag);
        List<UUID> ids = hasIds ? defaultPasswordAccountIds() : List.of(new UUID(0, 0));
        if (hasIds && ids.isEmpty()) {
            return new PageResponse<>(List.of(), 0, safePage, safeSize);
        }

        var result = userRepository.search(
                role != null,
                role != null ? role : UserRole.RESTAURANT_ADMIN,
                "active".equals(status) || "inactive".equals(status),
                "active".equals(status),
                hasIds,
                ids,
                "neverLoggedIn".equals(flag),
                hasQuery,
                like,
                restaurantId != null,
                restaurantId != null ? restaurantId : new UUID(0, 0),
                PageRequest.of(safePage, safeSize, sorting));

        List<User> users = result.getContent();
        Map<UUID, List<RestaurantSummary>> byUser = membershipsFor(users);
        List<SuperAdminUserResponse> items = users.stream()
                .map(u -> toResponse(u, byUser.getOrDefault(u.getId(), List.of())))
                .toList();
        return new PageResponse<>(items, result.getTotalElements(), safePage, safeSize);
    }

    @Transactional(readOnly = true)
    public List<UserRef> options() {
        return userRepository.findAllByOrderByCreatedAtAsc().stream()
                .map(u -> new UserRef(u.getId(), u.getEmail(), u.getUsername(), u.isActive()))
                .toList();
    }

    @Transactional
    public SuperAdminUserResponse create(SuperAdminUserRequest request) {
        String email = normalizeEmail(request.email());
        String username = normalizeUsername(request.username());

        if (request.password() == null || request.password().isBlank()) {
            throw new BadRequestException(ErrorCode.PASSWORD_REQUIRED, "Yeni kullanıcı için şifre zorunludur");
        }
        requireStrongEnough(request.password());
        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException(ErrorCode.EMAIL_TAKEN, "Bu e-posta zaten kullanılıyor: " + email, Map.of("email", email));
        }
        if (username != null && userRepository.existsByUsername(username)) {
            throw new BadRequestException(ErrorCode.USERNAME_TAKEN, "Bu kullanıcı adı zaten kullanılıyor: " + username, Map.of("username", username));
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
        User user = find(targetUserId);

        String email = normalizeEmail(request.email());
        String username = normalizeUsername(request.username());

        if (!email.equals(user.getEmail()) && userRepository.existsByEmail(email)) {
            throw new BadRequestException(ErrorCode.EMAIL_TAKEN, "Bu e-posta zaten kullanılıyor: " + email, Map.of("email", email));
        }
        if (username != null
                && !username.equals(user.getUsername())
                && userRepository.existsByUsername(username)) {
            throw new BadRequestException(ErrorCode.USERNAME_TAKEN, "Bu kullanıcı adı zaten kullanılıyor: " + username, Map.of("username", username));
        }

        // Son süper admin yetkisini kaybederse panele kimse giremez.
        if (user.getRole() == UserRole.SUPER_ADMIN && request.role() != UserRole.SUPER_ADMIN) {
            if (Objects.equals(actingUserId, targetUserId)) {
                throw new BadRequestException(ErrorCode.CANNOT_REMOVE_OWN_SUPER_ADMIN, "Kendi süper admin yetkinizi kaldıramazsınız");
            }
            requireAnotherActiveSuperAdminExists(ErrorCode.LAST_SUPER_ADMIN_DEMOTE, "Son süper admin hesabının yetkisi kaldırılamaz");
        }

        user.setEmail(email);
        user.setUsername(username);
        user.setRole(request.role());
        if (request.password() != null && !request.password().isBlank()) {
            requireStrongEnough(request.password());
            user.setPasswordHash(passwordEncoder.encode(request.password()));
            user.setPasswordChangedAt(java.time.Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS));
        }
        userRepository.save(user);

        List<RestaurantSummary> restaurants = replaceMemberships(user.getId(), request.restaurantIds());
        return toResponse(user, restaurants);
    }

    /** Hesabı silmeden girişi kapatır/açar; mevcut oturumlar sonraki istekte düşer. */
    @Transactional
    public SuperAdminUserResponse setActive(UUID actingUserId, UUID targetUserId, boolean active) {
        User user = find(targetUserId);
        if (!active) {
            if (Objects.equals(actingUserId, targetUserId)) {
                throw new BadRequestException(ErrorCode.CANNOT_DISABLE_SELF, "Kendi hesabınızı devre dışı bırakamazsınız");
            }
            if (user.getRole() == UserRole.SUPER_ADMIN) {
                requireAnotherActiveSuperAdminExists(ErrorCode.LAST_SUPER_ADMIN_DISABLE, "Son aktif süper admin hesabı devre dışı bırakılamaz");
            }
        }
        user.setActive(active);
        userRepository.save(user);
        return toResponse(user, membershipsFor(List.of(user)).getOrDefault(user.getId(), List.of()));
    }

    @Transactional
    public void delete(UUID actingUserId, UUID targetUserId) {
        User user = find(targetUserId);

        if (Objects.equals(actingUserId, targetUserId)) {
            throw new BadRequestException(ErrorCode.CANNOT_DELETE_SELF, "Kendi hesabınızı silemezsiniz");
        }
        if (user.getRole() == UserRole.SUPER_ADMIN) {
            throw new BadRequestException(ErrorCode.SUPER_ADMIN_NOT_DELETABLE, "Süper admin hesapları silinemez");
        }

        restaurantAdminRepository.deleteByUserId(targetUserId);
        userRepository.delete(user);
    }

    @Transactional(readOnly = true)
    public long countDefaultPasswordAccounts() {
        return defaultPasswordAccountIds().size();
    }

    private List<UUID> defaultPasswordAccountIds() {
        return SeedAccounts.DEFAULT_PASSWORDS.keySet().stream()
                .map(userRepository::findByEmail)
                .flatMap(java.util.Optional::stream)
                .filter(this::usesDefaultPassword)
                .map(User::getId)
                .toList();
    }

    @Transactional
    public void addRestaurant(UUID userId, UUID restaurantId) {
        find(userId);
        restaurantRepository
                .findById(restaurantId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.RESTAURANT_NOT_FOUND, "Restoran bulunamadı: " + restaurantId));
        if (restaurantAdminRepository.existsByUserIdAndRestaurantId(userId, restaurantId)) {
            return;
        }
        RestaurantAdmin membership = new RestaurantAdmin();
        membership.setUserId(userId);
        membership.setRestaurantId(restaurantId);
        restaurantAdminRepository.save(membership);
    }

    private User find(UUID id) {
        return userRepository.findById(id).orElseThrow(() -> new NotFoundException(ErrorCode.USER_NOT_FOUND, "Kullanıcı bulunamadı: " + id));
    }

    /** Üyelikleri ve restoranları toplu çeker (kullanıcı başına sorgu yok). */
    private Map<UUID, List<RestaurantSummary>> membershipsFor(List<User> users) {
        if (users.isEmpty()) {
            return Map.of();
        }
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
                byUser.computeIfAbsent(m.getUserId(), k -> new ArrayList<>()).add(RestaurantSummary.from(restaurant));
            }
        }
        return byUser;
    }

    private List<RestaurantSummary> replaceMemberships(UUID userId, List<UUID> restaurantIds) {
        restaurantAdminRepository.deleteByUserId(userId);
        if (restaurantIds == null || restaurantIds.isEmpty()) {
            return List.of();
        }

        List<UUID> distinctIds = restaurantIds.stream().distinct().toList();
        List<Restaurant> restaurants = restaurantRepository.findAllById(distinctIds);
        if (restaurants.size() != distinctIds.size()) {
            throw new BadRequestException(ErrorCode.SELECTED_RESTAURANT_NOT_FOUND, "Seçilen restoranlardan biri bulunamadı");
        }

        for (Restaurant restaurant : restaurants) {
            RestaurantAdmin membership = new RestaurantAdmin();
            membership.setUserId(userId);
            membership.setRestaurantId(restaurant.getId());
            restaurantAdminRepository.save(membership);
        }
        return restaurants.stream().map(RestaurantSummary::from).toList();
    }

    private void requireAnotherActiveSuperAdminExists(ErrorCode code, String message) {
        if (userRepository.countByRoleAndActiveTrue(UserRole.SUPER_ADMIN) <= 1) {
            throw new BadRequestException(code, message);
        }
    }

    private boolean usesDefaultPassword(User user) {
        String known = SeedAccounts.DEFAULT_PASSWORDS.get(user.getEmail());
        return known != null && passwordEncoder.matches(known, user.getPasswordHash());
    }

    private void requireStrongEnough(String password) {
        if (password.length() < limits.passwordMinLength()) {
            throw new BadRequestException(ErrorCode.PASSWORD_TOO_SHORT, "Şifre en az 8 karakter olmalı", Map.of("min", limits.passwordMinLength()));
        }
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }

    /**
     * Boş kullanıcı adı null saklanır ("" unique kısıtını çakıştırır). Geçersiz karakter veritabanı kısıtına
     * (users_username_format) çarpıp 500 vermesin diye burada aynı kural uygulanır.
     */
    private String normalizeUsername(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        String trimmed = username.trim();
        if (!USERNAME_PATTERN.matcher(trimmed).matches()) {
            throw new BadRequestException(
                    ErrorCode.USERNAME_INVALID,
                    "Kullanıcı adı 3-32 karakter olmalı; yalnızca harf, rakam, alt çizgi ve nokta kullanılabilir.");
        }
        return trimmed;
    }

    private SuperAdminUserResponse toResponse(User user, List<RestaurantSummary> restaurants) {
        return new SuperAdminUserResponse(
                user.getId(),
                user.getEmail(),
                user.getUsername(),
                user.getRole(),
                user.isActive(),
                user.getCreatedAt(),
                user.getLastLoginAt(),
                usesDefaultPassword(user),
                user.isTotpEnabled(),
                restaurants);
    }
}
