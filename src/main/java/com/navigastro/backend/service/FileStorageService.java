package com.navigastro.backend.service;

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

/**
 * Eski Supabase Storage "menu-images" bucket'ının yerel disk karşılığı. Dosyalar
 * restaurants/{restaurantId}/{context}/{uuid}.jpg yapısında saklanır (orijinal
 * konvansiyonla aynı) — bir restoranın admini sadece kendi klasörüne yazabilir/silebilir,
 * bu kontrol burada (path prefix doğrulaması) ve çağıran controller'da (requireAdminAccess) yapılır.
 */
@Service
public class FileStorageService {

    private static final Set<String> ALLOWED_CONTEXTS = Set.of("products", "categories", "logo", "cover", "bg");
    private static final long MAX_SIZE_BYTES = 5L * 1024 * 1024;
    private static final String URL_MARKER = "/uploads/";

    private final Path root;

    public FileStorageService(@Value("${navigastro.uploads.dir}") String uploadsDir) {
        this.root = Paths.get(uploadsDir).toAbsolutePath().normalize();
    }

    public String store(UUID restaurantId, String context, MultipartFile file) {
        if (!ALLOWED_CONTEXTS.contains(context)) {
            throw new BadRequestException("Geçersiz yükleme bağlamı: " + context);
        }
        if (file.isEmpty()) {
            throw new BadRequestException("Dosya boş");
        }
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw new BadRequestException("Dosya 5 MB sınırını aşıyor");
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new BadRequestException("Sadece görsel dosyaları yüklenebilir");
        }

        String relativePath = "restaurants/%s/%s/%s.jpg".formatted(restaurantId, context, UUID.randomUUID());
        Path target = root.resolve(relativePath).normalize();
        if (!target.startsWith(root)) {
            throw new BadRequestException("Geçersiz dosya yolu");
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
