package com.navigastro.backend.service;

import java.io.InputStream;
import org.springframework.core.io.ClassPathResource;
import com.navigastro.backend.config.AppLimits;
import java.util.Map;
import com.navigastro.backend.exception.ErrorCode;
import com.navigastro.backend.exception.BadRequestException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** Dosyalar restaurants/{restaurantId}/{context}/{uuid}.jpg altında saklanır; path prefix doğrulaması admini kendi klasörüne sınırlar. */
@Service
public class FileStorageService {

    private static final Set<String> ALLOWED_CONTEXTS = Set.of("products", "categories", "logo", "cover", "bg", "staff");
    private static final String URL_MARKER = "/uploads/";

    private final Path root;

    private final long maxSizeBytes;

    public FileStorageService(@Value("${navigastro.uploads.dir}") String uploadsDir, AppLimits limits) {
        this.maxSizeBytes = limits.maxImageBytes();
        this.root = Paths.get(uploadsDir).toAbsolutePath().normalize();
    }

    public String store(UUID restaurantId, String context, MultipartFile file) {
        if (!ALLOWED_CONTEXTS.contains(context)) {
            throw new BadRequestException(ErrorCode.UPLOAD_INVALID_CONTEXT, "Geçersiz yükleme bağlamı: " + context);
        }
        if (file.isEmpty()) {
            throw new BadRequestException(ErrorCode.UPLOAD_EMPTY, "Dosya boş");
        }
        if (file.getSize() > maxSizeBytes) {
            throw new BadRequestException(ErrorCode.UPLOAD_TOO_LARGE, "Dosya boyut sınırını aşıyor", Map.of("maxMb", maxSizeBytes / (1024 * 1024)));
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new BadRequestException(ErrorCode.UPLOAD_NOT_IMAGE, "Sadece görsel dosyaları yüklenebilir");
        }

        String relativePath = "restaurants/%s/%s/%s.jpg".formatted(restaurantId, context, UUID.randomUUID());
        Path target = root.resolve(relativePath).normalize();
        if (!target.startsWith(root)) {
            throw new BadRequestException(ErrorCode.UPLOAD_INVALID_PATH, "Geçersiz dosya yolu");
        }

        try {
            Files.createDirectories(target.getParent());
            file.transferTo(target);
        } catch (IOException e) {
            throw new RuntimeException("Dosya kaydedilemedi", e);
        }
        return relativePath;
    }

    /** Bir restoranın adminin sadece kendi restoranına ait dosyaları silebilmesini garanti eder. */
    public void delete(UUID restaurantId, String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return;
        }
        String requiredPrefix = "restaurants/" + restaurantId + "/";
        if (!relativePath.startsWith(requiredPrefix)) {
            return;
        }
        Path target = root.resolve(relativePath).normalize();
        if (!target.startsWith(root)) {
            return;
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException ignored) {
            // Dosya zaten yoksa ya da kilitliyse sessizce geç — kritik değil.
        }
    }

    /**
     * Yüklenmiş bir dosyayı okumak için açar (önce disk, yoksa pakete gömülü demo görselleri). Bulunamazsa ya da
     * yol dışarı çıkıyorsa null döner; çağıran akışı kapatmalıdır.
     */
    public InputStream open(String relativePath) throws IOException {
        if (relativePath == null || relativePath.isBlank() || relativePath.contains("..")) {
            return null;
        }
        Path target = root.resolve(relativePath).normalize();
        if (target.startsWith(root) && Files.isRegularFile(target)) {
            return Files.newInputStream(target);
        }
        ClassPathResource seed = new ClassPathResource("seed-images/" + relativePath);
        return seed.exists() ? seed.getInputStream() : null;
    }

    /** Restoran silinirken ona ait tüm yüklenmiş dosyaları kaldırır. */
    public void deleteRestaurantFiles(UUID restaurantId) {
        Path dir = root.resolve("restaurants").resolve(restaurantId.toString()).normalize();
        if (!dir.startsWith(root) || !Files.exists(dir)) {
            return;
        }
        try (var paths = Files.walk(dir)) {
            paths.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // Kilitli dosya kritik değil.
                }
            });
        } catch (IOException ignored) {
            // Klasör okunamadıysa sessizce geç.
        }
    }

    public static String relativePathFromUrl(String url) {
        if (url == null) {
            return null;
        }
        int idx = url.indexOf(URL_MARKER);
        if (idx == -1) {
            return null;
        }
        return url.substring(idx + URL_MARKER.length());
    }
}
