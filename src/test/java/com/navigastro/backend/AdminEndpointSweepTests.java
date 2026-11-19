package com.navigastro.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Tarama testi: koddaki TÜM {@code /api/admin/{slug}/...} uç noktalarını otomatik bulur (yeni eklenen uç nokta da
 * kapsanır) ve her birini (a) oturumsuz, (b) başka bir restoranın yöneticisiyle dener. İkisi de asla başarılı
 * (2xx) ya da sunucu hatası (5xx) olmamalı.
 */
@ExtendWith(ClearRateLimits.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminEndpointSweepTests {

    private static final String OTHER_SLUG = "qir7-5imv"; // testadmin'in erişimi olmayan restoran
    private static final String ANY_UUID = "00000000-0000-0000-0000-000000000099";

    @Autowired MockMvc mvc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mappings;

    String admin;

    record Endpoint(HttpMethod method, String path) {
        @Override
        public String toString() {
            return method + " " + path;
        }
    }

    @BeforeEach
    void login() throws Exception {
        String res = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"testadmin\",\"password\":\"test1234\"}"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        Matcher m = Pattern.compile("\"token\":\"([^\"]+)\"").matcher(res);
        if (!m.find()) throw new IllegalStateException(res);
        admin = m.group(1);
    }

    private List<Endpoint> adminEndpoints() {
        List<Endpoint> out = new ArrayList<>();
        for (RequestMappingInfo info : mappings.getHandlerMethods().keySet()) {
            if (info.getPathPatternsCondition() == null) continue;
            for (var pattern : info.getPathPatternsCondition().getPatterns()) {
                String p = pattern.getPatternString();
                if (!p.startsWith("/api/admin/{slug}")) continue;
                for (var method : info.getMethodsCondition().getMethods()) {
                    String path = p.replace("{slug}", OTHER_SLUG).replaceAll("\\{[^/}]+}", ANY_UUID);
                    out.add(new Endpoint(HttpMethod.valueOf(method.name()), path));
                }
            }
        }
        return out;
    }

    private int statusOf(Endpoint e, String token) throws Exception {
        MockHttpServletRequestBuilder req = MockMvcRequestBuilders.request(e.method(), e.path());
        if (token != null) req = req.header("Authorization", "Bearer " + token);
        if (e.method() != HttpMethod.GET && e.method() != HttpMethod.DELETE) {
            req = req.contentType(MediaType.APPLICATION_JSON).content("{}");
        }
        return mvc.perform(req).andReturn().getResponse().getStatus();
    }

    @Test
    void sweepFindsTheAdminSurface() {
        // Tarama sessizce boş kalırsa (ör. yol kalıbı değişirse) diğer testler hiçbir şeyi denetlemez.
        assertThat(adminEndpoints()).hasSizeGreaterThan(25);
    }

    @Test
    void noAdminEndpointWorksWithoutLogin() throws Exception {
        List<String> bad = new ArrayList<>();
        for (Endpoint e : adminEndpoints()) {
            int s = statusOf(e, null);
            if (s != 401 && s != 403) bad.add(e + " -> " + s);
        }
        assertThat(bad).as("oturumsuz çağrı 401/403 vermeli").isEmpty();
    }

    @Test
    void noAdminEndpointWorksOnAnotherRestaurant() throws Exception {
        List<String> bad = new ArrayList<>();
        for (Endpoint e : adminEndpoints()) {
            int s = statusOf(e, admin);
            if (s >= 500 || (s >= 200 && s < 300)) bad.add(e + " -> " + s);
        }
        assertThat(bad).as("başka restoranın yolu başarılı olmamalı, sunucu hatası vermemeli").isEmpty();
    }
}
