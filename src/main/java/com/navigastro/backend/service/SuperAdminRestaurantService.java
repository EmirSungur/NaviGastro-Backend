package com.navigastro.backend.service;

import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.dto.SuperAdminRestaurantRequest;
import com.navigastro.backend.dto.SuperAdminRestaurantResponse;
import com.navigastro.backend.dto.UserRef;
import com.navigastro.backend.entity.Restaurant;
import com.navigastro.backend.entity.RestaurantAdmin;
import com.navigastro.backend.entity.Settings;
import com.navigastro.backend.entity.User;
import com.navigastro.backend.exception.BadRequestException;
import com.navigastro.backend.exception.NotFoundException;
import com.navigastro.backend.repository.ProductRepository;
import com.navigastro.backend.repository.RestaurantAdminRepository;
import com.navigastro.backend.repository.RestaurantRepository;
import com.navigastro.backend.repository.SettingsRepository;
import com.navigastro.backend.repository.UserRepository;
import jakarta.persistence.EntityManager;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Süper admin panelinde restoran listeleme, oluşturma, düzenleme, pasife alma, silme ve yönetici atama. */
@Service
@RequiredArgsConstructor
public class SuperAdminRestaurantService {

    private static final Pattern SLUG = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");
    private static final String ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RestaurantRepository restaurantRepository;
    private final RestaurantAdminRepository restaurantAdminRepository;
    private final ProductRepository productRepository;
    private final SettingsRepository settingsRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;
    private final EntityManager entityManager;

    @Transactional(readOnly = true)
    public List<SuperAdminRestaurantResponse> list() {
        List<Restaurant> restaurants = restaurantRepository.findAll();
        List<UUID> ids = restaurants.stream().map(Restaurant::getId).toList();
        Map<UUID, List<UserRef>> admins = adminsFor(ids);
        Map<UUID, Long> products = toMap(productRepository.countProductsPerRestaurant());
        Map<UUID, String> tokens = settingsRepository.findByRestaurantIdIn(ids).stream()
                .collect(Collectors.toMap(Settings::getRestaurantId, Settings::getQrToken, (a, b) -> a));

        return restaurants.stream()
                .map(r -> toResponse(
                        r, admins.getOrDefault(r.getId(), List.of()), products.getOrDefault(r.getId(), 0L), tokens.get(r.getId())))
                .sorted((a, b) -> a.name().compareToIgnoreCase(b.name()))
                .toList();
    }

    @Transactional
    public SuperAdminRestaurantResponse create(SuperAdminRestaurantRequest request) {
        String slug = normalizeSlug(request.slug());
        if (slug == null) {
            slug = suggestSlug(request.name());
        } else if (restaurantRepository.findBySlug(slug).isPresent()) {
            throw new BadRequestException(ErrorCode.SLUG_TAKEN, "Bu adres (slug) zaten kullanılıyor: " + slug, Map.of("slug", slug));
        }
        Restaurant restaurant = new Restaurant();
        restaurant.setName(request.name().trim());
        restaurant.setSlug(slug);
        restaurantRepository.save(restaurant);
        return respond(restaurant);
    }

    @Transactional
    public SuperAdminRestaurantResponse update(UUID id, SuperAdminRestaurantRequest request) {
        Restaurant restaurant = find(id);
        String slug = normalizeSlug(request.slug());
        if (slug == null) {
            slug = restaurant.getSlug();
        } else if (!slug.equals(restaurant.getSlug()) && restaurantRepository.findBySlug(slug).isPresent()) {
            throw new BadRequestException(ErrorCode.SLUG_TAKEN, "Bu adres (slug) zaten kullanılıyor: " + slug, Map.of("slug", slug));
        }
        restaurant.setName(request.name().trim());
        restaurant.setSlug(slug);
        restaurantRepository.save(restaurant);
        return respond(restaurant);
    }

    /** Pasif restoranın müşteri menüsü kapanır; veriler ve yönetim paneli durur. */
    @Transactional
    public SuperAdminRestaurantResponse setActive(UUID id, boolean active) {
        Restaurant restaurant = find(id);
        restaurant.setActive(active);
        restaurantRepository.save(restaurant);
        return respond(restaurant);
    }

    /** Restoranın yöneticilerini verilen kullanıcı listesiyle birebir eşitler. */
    @Transactional
    public SuperAdminRestaurantResponse setAdmins(UUID id, List<UUID> userIds) {
        Restaurant restaurant = find(id);
        List<UUID> distinct = userIds.stream().distinct().toList();
        if (userRepository.findAllById(distinct).size() != distinct.size()) {
            throw new BadRequestException(ErrorCode.SELECTED_USER_NOT_FOUND, "Seçilen kullanıcılardan biri bulunamadı");
        }
        restaurantAdminRepository.deleteByRestaurantId(id);
        restaurantAdminRepository.flush();
        for (UUID userId : distinct) {
            RestaurantAdmin membership = new RestaurantAdmin();
            membership.setUserId(userId);
            membership.setRestaurantId(id);
            restaurantAdminRepository.save(membership);
        }
        return respond(restaurant);
    }

    /**
     * Restoranı ve tüm verisini (ürün, kategori, etiket, alerjen, ayarlar, yönetici üyelikleri,
     * yüklenmiş dosyalar) kalıcı olarak siler. Yanlışlıkla silmeye karşı slug'ın aynen
     * yazılması zorunludur.
     */
    @Transactional
    public void delete(UUID id, String confirmSlug) {
        Restaurant restaurant = find(id);
        if (!restaurant.getSlug().equals(confirmSlug)) {
            throw new BadRequestException(ErrorCode.DELETE_CONFIRM_MISMATCH, "Silmeyi onaylamak için restoran adresini (slug) aynen girin");
        }
        // Ürünler önce: kategori/etiket/alerjen silinmeden bağlantı tabloları temizlensin.
        for (String table : List.of("products", "categories", "tags", "allergens", "staff_members", "settings", "restaurant_admins")) {
            entityManager
                    .createNativeQuery("delete from " + table + " where restaurant_id = :id")
                    .setParameter("id", id)
                    .executeUpdate();
        }
        entityManager.createNativeQuery("delete from restaurants where id = :id").setParameter("id", id).executeUpdate();
        entityManager.flush();
        fileStorageService.deleteRestaurantFiles(id);
    }

    public long count() {
        return restaurantRepository.count();
    }

    public long countActive() {
        return restaurantRepository.countByActiveTrue();
    }

    /** Hiç yöneticisi olmayan restoranlar. */
    public long countWithoutAdmin() {
        return restaurantRepository.count() - restaurantAdminRepository.countAdminsPerRestaurant().size();
    }

    /** Ayarları hiç kaydedilmemiş restoranlar (menü bağlantısı henüz token'sız). */
    public long countWithoutSettings() {
        return restaurantRepository.count() - settingsRepository.count();
    }

    private Restaurant find(UUID id) {
        return restaurantRepository.findById(id).orElseThrow(() -> new NotFoundException(ErrorCode.RESTAURANT_NOT_FOUND, "Restoran bulunamadı: " + id));
    }

    private SuperAdminRestaurantResponse respond(Restaurant restaurant) {
        UUID id = restaurant.getId();
        List<UserRef> admins = adminsFor(List.of(id)).getOrDefault(id, List.of());
        long products = toMap(productRepository.countProductsPerRestaurant()).getOrDefault(id, 0L);
        String token = settingsRepository.findByRestaurantId(id).map(Settings::getQrToken).orElse(null);
        return toResponse(restaurant, admins, products, token);
    }

    private Map<UUID, List<UserRef>> adminsFor(List<UUID> restaurantIds) {
        if (restaurantIds.isEmpty()) {
            return Map.of();
        }
        List<RestaurantAdmin> memberships = restaurantAdminRepository.findByRestaurantIdIn(restaurantIds);
        Map<UUID, User> users = userRepository
                .findAllById(memberships.stream().map(RestaurantAdmin::getUserId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(User::getId, u -> u));
        Map<UUID, List<UserRef>> result = new HashMap<>();
        for (RestaurantAdmin m : memberships) {
            User u = users.get(m.getUserId());
            if (u != null) {
                result.computeIfAbsent(m.getRestaurantId(), k -> new java.util.ArrayList<>())
                        .add(new UserRef(u.getId(), u.getEmail(), u.getUsername(), u.isActive()));
            }
        }
        return result;
    }

    private String normalizeSlug(String slug) {
        if (slug == null || slug.isBlank()) {
            return null;
        }
        String s = slug.trim().toLowerCase();
        if (s.length() < 3 || s.length() > 60 || !SLUG.matcher(s).matches()) {
            throw new BadRequestException(ErrorCode.SLUG_INVALID, "Adres yalnızca küçük harf, rakam ve tire içermeli (3-60 karakter)");
        }
        if (SlugRules.isReserved(s)) {
            throw new BadRequestException(ErrorCode.SLUG_RESERVED, "Bu ad uygulamanın kendi yolu olduğu için adres olamaz: " + s, Map.of("slug", s));
        }
        return s;
    }

    /**
     * Restoran adından boş ve geçerli bir adres önerir: "Lezzet Sofrası" -> "lezzet-sofrasi"; kullanımdaysa ya da
     * ayrılmış bir adsa "lezzet-sofrasi-2", "-3"... denenir. Ad adrese çevrilemezse rastgele bir adres döner.
     */
    @Transactional(readOnly = true)
    public String suggestSlug(String name) {
        String base = SlugRules.slugify(name);
        if (base.isEmpty()) {
            return randomUniqueSlug();
        }
        String candidate = base;
        for (int n = 2; unavailable(candidate); n++) {
            if (n > 99) {
                return randomUniqueSlug();
            }
            candidate = base + "-" + n;
        }
        return candidate;
    }

    private boolean unavailable(String slug) {
        return SlugRules.isReserved(slug) || restaurantRepository.findBySlug(slug).isPresent();
    }

    private String randomUniqueSlug() {
        for (int attempt = 0; attempt < 20; attempt++) {
            String candidate = part() + "-" + part();
            if (restaurantRepository.findBySlug(candidate).isEmpty()) {
                return candidate;
            }
        }
        throw new IllegalStateException("Benzersiz slug üretilemedi");
    }

    private static String part() {
        StringBuilder sb = new StringBuilder(4);
        for (int i = 0; i < 4; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    private static Map<UUID, Long> toMap(List<Object[]> rows) {
        Map<UUID, Long> map = new HashMap<>();
        for (Object[] row : rows) {
            map.put((UUID) row[0], (Long) row[1]);
        }
        return map;
    }

    private static SuperAdminRestaurantResponse toResponse(
            Restaurant r, List<UserRef> admins, long products, String qrToken) {
        return new SuperAdminRestaurantResponse(
                r.getId(), r.getSlug(), r.getName(), r.getCreatedAt(), r.isActive(), qrToken, admins.size(), products, admins);
    }
}
