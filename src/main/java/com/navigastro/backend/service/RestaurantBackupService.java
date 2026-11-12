package com.navigastro.backend.service;

import com.navigastro.backend.dto.AllergenResponse;
import com.navigastro.backend.dto.CategoryResponse;
import com.navigastro.backend.dto.ProductResponse;
import com.navigastro.backend.dto.SettingsAdminResponse;
import com.navigastro.backend.dto.TagResponse;
import com.navigastro.backend.entity.Restaurant;
import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.exception.NotFoundException;
import com.navigastro.backend.repository.AllergenRepository;
import com.navigastro.backend.repository.CategoryRepository;
import com.navigastro.backend.repository.ProductRepository;
import com.navigastro.backend.repository.RestaurantRepository;
import com.navigastro.backend.repository.SettingsRepository;
import com.navigastro.backend.repository.TagRepository;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Bir restoranın menüsünü (ayarlar, kategoriler, ürünler, alerjenler, etiketler) ve yüklenmiş görsellerini
 * tek bir ZIP dosyası olarak hazırlar. Restoran silinmeden önce kalıcı bir kopya almak içindir.
 *
 * <p>Veri okuma (işlem içinde) ile ZIP yazma (akış) ayrıdır: önce {@link #prepare}, sonra {@link #write}.
 */
@Service
@RequiredArgsConstructor
public class RestaurantBackupService {

    private static final Pattern UPLOAD_URL = Pattern.compile("/uploads/([^\"\\\\]+)");

    private final RestaurantRepository restaurantRepository;
    private final SettingsRepository settingsRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final AllergenRepository allergenRepository;
    private final TagRepository tagRepository;
    private final FileStorageService fileStorageService;
    private final JsonMapper jsonMapper;

    /** ZIP'e yazılacak hazır içerik: menü JSON'u ve içinde geçen görsellerin yükleme klasörüne göre yolları. */
    public record Prepared(String slug, byte[] menuJson, List<String> imagePaths) {}

    @Transactional(readOnly = true)
    public Prepared prepare(UUID restaurantId) {
        Restaurant restaurant = restaurantRepository
                .findById(restaurantId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.RESTAURANT_NOT_FOUND, "Restoran bulunamadı: " + restaurantId));

        Map<String, Object> restaurantInfo = new LinkedHashMap<>();
        restaurantInfo.put("id", restaurant.getId());
        restaurantInfo.put("slug", restaurant.getSlug());
        restaurantInfo.put("name", restaurant.getName());
        restaurantInfo.put("active", restaurant.isActive());
        restaurantInfo.put("createdAt", restaurant.getCreatedAt());

        Map<String, Object> menu = new LinkedHashMap<>();
        menu.put("formatVersion", 1);
        menu.put("exportedAt", Instant.now().toString());
        menu.put("restaurant", restaurantInfo);
        menu.put("settings", settingsRepository.findByRestaurantId(restaurantId).map(SettingsAdminResponse::from).orElse(null));
        menu.put("categories", categoryRepository.findByRestaurantIdOrderBySortOrderAsc(restaurantId).stream().map(CategoryResponse::from).toList());
        menu.put("allergens", allergenRepository.findByRestaurantIdOrderBySortOrderAsc(restaurantId).stream().map(AllergenResponse::from).toList());
        menu.put("tags", tagRepository.findByRestaurantIdOrderBySortOrderAsc(restaurantId).stream().map(TagResponse::from).toList());
        menu.put("products", productRepository.findByRestaurantIdOrderBySortOrderAsc(restaurantId).stream().map(ProductResponse::from).toList());

        String json = jsonMapper.writerWithDefaultPrettyPrinter().writeValueAsString(menu);

        // JSON'da geçen tüm yükleme adreslerinden görsel yollarını topla (tekrarsız, sıralı).
        Set<String> paths = new LinkedHashSet<>();
        Matcher m = UPLOAD_URL.matcher(json);
        while (m.find()) {
            paths.add(m.group(1));
        }
        return new Prepared(restaurant.getSlug(), json.getBytes(StandardCharsets.UTF_8), new ArrayList<>(paths));
    }

    /** ZIP'i yazar: menu.json, OKU-BENI.txt, uploads/... görselleri (bulunamayanlar eksik-dosyalar.txt'e yazılır). */
    public void write(Prepared prepared, OutputStream out) throws IOException {
        ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8);
        List<String> missing = new ArrayList<>();

        zip.putNextEntry(new ZipEntry("menu.json"));
        zip.write(prepared.menuJson());
        zip.closeEntry();

        for (String path : prepared.imagePaths()) {
            try (InputStream in = fileStorageService.open(path)) {
                if (in == null) {
                    missing.add(path);
                    continue;
                }
                zip.putNextEntry(new ZipEntry("uploads/" + path));
                in.transferTo(zip);
                zip.closeEntry();
            }
        }

        zip.putNextEntry(new ZipEntry("OKU-BENI.txt"));
        zip.write(readme(prepared, missing).getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();

        if (!missing.isEmpty()) {
            zip.putNextEntry(new ZipEntry("eksik-dosyalar.txt"));
            zip.write(String.join("\n", missing).getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        zip.finish();
    }

    private static String readme(Prepared prepared, List<String> missing) {
        return """
                NaviGastro menü yedeği: %s
                Alındığı tarih: %s

                İçerik
                - menu.json   : restoran bilgisi, ayarlar, kategoriler, ürünler, alerjenler ve etiketler
                - uploads/    : menüde kullanılan görseller (menu.json'daki adreslerle aynı yollar)

                Görsel sayısı: %d%s

                Bu dosya bir yedektir; içindeki QR token'ı da gizli kabul edin, güvenli bir yerde saklayın.
                """
                .formatted(
                        prepared.slug(),
                        Instant.now(),
                        prepared.imagePaths().size() - missing.size(),
                        missing.isEmpty() ? "" : " (" + missing.size() + " görsel bulunamadı: eksik-dosyalar.txt)");
    }
}
