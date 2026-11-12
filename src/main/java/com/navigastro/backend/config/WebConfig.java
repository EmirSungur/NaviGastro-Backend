package com.navigastro.backend.config;

import java.nio.file.Paths;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${navigastro.uploads.dir}")
    private String uploadsDir;

    /** Önce disk (yüklenenler), sonra classpath (demo görselleri). */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String diskLocation =
                Paths.get(uploadsDir).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(diskLocation, "classpath:/seed-images/")
                // Dosya adları UUID ve içerik değişmez: uzun süre önbelleğe alınabilir.
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic().immutable());
    }
}
