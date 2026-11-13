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
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** restaurants/{id}/{context}/{uuid}.jpg; yol öneki doğrulaması admini kendi klasörüne sınırlar. */
@Service
public class FileStorageService {

    /** Bağlam -> kaydedilecek en uzun kenar (px): ekranda bundan büyük gösterilmez, yüklenen görsel bu boyuta indirilir. */
    private static final Map<String, Integer> MAX_SIDE =
            Map.of("products", 1200, "categories", 1000, "logo", 512, "cover", 1600, "bg", 1600, "staff", 800);
    private static final String URL_MARKER = "/uploads/";

    private final Path root;

    private final long maxSizeBytes;

    public FileStorageService(@Value("${navigastro.uploads.dir}") String uploadsDir, AppLimits limits) {
        this.maxSizeBytes = limits.maxImageBytes();
        this.root = Paths.get(uploadsDir).toAbsolutePath().normalize();
    }

    public String store(UUID restaurantId, String context, MultipartFile file) {
        if (!MAX_SIDE.containsKey(context)) {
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

        byte[] jpeg;
        try {
            jpeg = ImageProcessor.resizeToJpeg(file.getBytes(), MAX_SIDE.get(context));
        } catch (IOException | RuntimeException e) {
            throw new BadRequestException(ErrorCode.UPLOAD_NOT_IMAGE, "Dosya geçerli bir görsel değil");
        }
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, jpeg);
        } catch (IOException e) {
            throw new RuntimeException("Dosya kaydedilemedi", e);
        }
        return relativePath;
    }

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
            // yoksay
        }
    }

    /** Yüklenmiş dosyayı açar (önce disk, sonra gömülü demo görselleri); yoksa null. Çağıran akışı kapatır. */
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
                    // yoksay
                }
            });
        } catch (IOException ignored) {
            // yoksay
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
