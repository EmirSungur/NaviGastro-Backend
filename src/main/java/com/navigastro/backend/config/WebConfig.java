package com.navigastro.backend.config;

import java.nio.file.Paths;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Yüklenen görselleri /uploads/** altında herkese açık statik dosya olarak sunar. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${navigastro.uploads.dir}")
    private String uploadsDir;

    /** Disk (panelden yüklenen) + classpath (demo görselleri) sırayla denenir; disk önce, üzerine yazabilsin diye. */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String diskLocation =
                Paths.get(uploadsDir).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(diskLocation, "classpath:/seed-images/")
                // Yüklenen dosyaların adı her seferinde yeni (UUID) olur, içerikleri değişmez: tarayıcı/CDN uzun süre saklayabilir.
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic().immutable());
    }
}
