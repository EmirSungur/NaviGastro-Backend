package com.navigastro.backend.security;

import com.navigastro.backend.entity.UserRole;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Value("${navigastro.cors.allowed-origins}")
    private List<String> allowedOrigins;

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // sendError() sonrası Tomcat /error'a yönlendirir ve zincir bu
                        // yönlendirmede yeniden çalışır. O anda SecurityContext boş olduğu
                        // için istek anonim görünür ve gerçek durum kodunun (ör. 403)
                        // üzerine 401 yazılırdı. Hata yönlendirmesini muaf tutuyoruz.
                        .dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()
                        .requestMatchers("/api/auth/**", "/api/menu/**", "/api/config", "/uploads/**", "/v3/api-docs/**")
                        .permitAll()
                        // Süper admin paneli yalnızca platform sahibine açık. Kullanıcı
                        // oluşturma/silme gibi işlemler burada olduğu için rol kontrolü
                        // servis katmanına bırakılmıyor, girişte kesiliyor.
                        .requestMatchers("/api/superadmin/**")
                        .hasRole(UserRole.SUPER_ADMIN.name())
                        .anyRequest()
                        .authenticated())
                .exceptionHandling(ex -> ex
                        // Kimlik yok/geçersiz -> 401
                        .authenticationEntryPoint((request, response, authException) ->
                                response.sendError(HttpServletResponse.SC_UNAUTHORIZED))
                        // Kimlik var ama yetki yetersiz (ör. restoran admini süper admin
                        // ucunu çağırıyor) -> 403. Frontend bu ikisini ayırt edebilmeli:
                        // 401'de login'e yönlendirilir, 403'te "yetkiniz yok" gösterilir.
                        .accessDeniedHandler((request, response, deniedException) ->
                                response.sendError(HttpServletResponse.SC_FORBIDDEN)))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /** Ayrı origin'de çalışan Next.js frontend'inin (varsayılan localhost:3000) API'yi çağırabilmesi için. */
    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
