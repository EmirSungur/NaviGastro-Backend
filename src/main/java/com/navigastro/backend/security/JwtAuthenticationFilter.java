package com.navigastro.backend.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final com.navigastro.backend.repository.UserRepository userRepository;

    /**
     * Asenkron yanıtlarda (ör. StreamingResponseBody ile menü yedeği indirme) istek sunucu tarafında ikinci kez
     * (ASYNC dispatch) filtre zincirinden geçer. OncePerRequestFilter bunu varsayılan olarak atlar; o zaman kimlik
     * yeniden kurulmaz ve yetkilendirme yanıtın sonunda reddederdi. Bu yüzden asenkron aşamada da çalışmalı.
     */
    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (header != null && header.startsWith("Bearer ")) {
            try {
                JwtService.AuthenticatedUser user = jwtService.parse(header.substring(7));
                // Devre dışı bırakılan ya da silinen kullanıcının eski token'ı da geçersiz sayılır.
                if (!userRepository.existsByIdAndActiveTrue(user.id())) {
                    SecurityContextHolder.clearContext();
                    filterChain.doFilter(request, response);
                    return;
                }
                var authentication = new UsernamePasswordAuthenticationToken(
                        user.id().toString(),
                        null,
                        List.of(new SimpleGrantedAuthority(user.role().authority())));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (JwtException | IllegalArgumentException ex) {
                SecurityContextHolder.clearContext();
            }
        }

        filterChain.doFilter(request, response);
    }
}
