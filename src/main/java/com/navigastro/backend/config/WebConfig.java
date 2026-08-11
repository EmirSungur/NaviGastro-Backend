package com.navigastro.backend.config;

import java.nio.file.Paths;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Yüklenen görselleri /uploads/** altında herkese açık statik dosya olarak sunar. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${navigastro.uploads.dir}")
    private String uploadsDir;

    /**
     * /uploads/** iki kaynaktan sunulur:
     * <ol>
     *   <li>Diskteki uploads klasörü — adminlerin panelden yüklediği görseller
     *       (çalışma zamanında oluşur, git'e girmez).</li>
     *   <li>classpath:/seed-images/ — Supabase'den taşınan demo restoran görselleri.
     *       Uygulamayla birlikte JAR içinde paketlendiği için ekip üyelerinde ve
     *       sunucuda ayrıca dosya kopyalamaya gerek kalmaz.</li>
     * </ol>
     * Sıra önemli: önce disk, sonra classpath. Böylece bir demo görselinin yerine
     * panelden yeni bir dosya yüklenirse diskteki sürüm öne geçer.
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String diskLocation =
                Paths.get(uploadsDir).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(diskLocation, "classpath:/seed-images/");
    }
}
