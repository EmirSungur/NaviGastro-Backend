package com.navigastro.backend;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Süper admin: dikkat sayaçları, yeni müşteri akışı, toplu işlem ve menü yedeği. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SuperAdminAdvancedTests {

    @Autowired MockMvc mvc;

    private String auth;

    @BeforeEach
    void login() throws Exception {
        String res = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"superadmin\",\"password\":\"superadmin123\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        var m = Pattern.compile("\"token\":\"([^\"]+)\"").matcher(res);
        if (!m.find()) throw new IllegalStateException(res);
        auth = "Bearer " + m.group(1);
    }

    private String firstId(String json) {
        var m = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(json);
        if (!m.find()) throw new IllegalStateException(json);
        return m.group(1);
    }

    private String createUser(String email) throws Exception {
        String res = mvc.perform(post("/api/superadmin/users")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"username\":null,\"password\":\"sifre12345\",\"role\":\"RESTAURANT_ADMIN\",\"restaurantIds\":[]}"
                                .formatted(email)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return firstId(res);
    }

    private String createRestaurant(String name, String slug) throws Exception {
        String res = mvc.perform(post("/api/superadmin/restaurants")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"slug\":\"%s\"}".formatted(name, slug)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return firstId(res);
    }

    // ---- Dikkat sayaçları ve bayrak filtreleri ----

    @Test
    void statsHaveAttentionCounters() throws Exception {
        mvc.perform(get("/api/superadmin/stats").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restaurantsWithoutAdmin").isNumber())
                .andExpect(jsonPath("$.restaurantsWithoutSettings").isNumber())
                .andExpect(jsonPath("$.usersNeverLoggedIn").isNumber());
    }

    @Test
    void defaultPasswordFlagListsOnlySeedAccounts() throws Exception {
        mvc.perform(get("/api/superadmin/users").param("flag", "defaultPassword").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items[*].email").value(hasItem("test@navigastro.dev")))
                .andExpect(jsonPath("$.items[*].email").value(hasItem("superadmin@navigastro.dev")));
    }

    @Test
    void neverLoggedInFlagListsActiveUsersWithoutLogin() throws Exception {
        String id = createUser("hic-girmedi@test.dev");
        mvc.perform(get("/api/superadmin/users").param("flag", "neverLoggedIn").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(hasItem(id)));
    }

    // ---- Yeni müşteri (onboarding) ----

    private static String onboardingJson(String name, String slug, String email) {
        return "{\"restaurantName\":\"%s\",\"slug\":\"%s\",\"adminEmail\":\"%s\",\"adminUsername\":null,\"adminPassword\":\"yonetici123\"}"
                .formatted(name, slug, email);
    }

    @Test
    void onboardingCreatesRestaurantAndAdminTogether() throws Exception {
        mvc.perform(post("/api/superadmin/onboarding")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(onboardingJson("Yeni Musteri", "yeni-musteri", "yonetici@yeni.dev")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restaurant.slug").value("yeni-musteri"))
                .andExpect(jsonPath("$.restaurant.adminCount").value(1))
                .andExpect(jsonPath("$.admin.email").value("yonetici@yeni.dev"))
                .andExpect(jsonPath("$.admin.restaurants[0].slug").value("yeni-musteri"));
    }

    // ---- Toplu işlem ----

    @Test
    void superAdminAccountsCannotBeDeleted() throws Exception {
        String other = firstId(mvc.perform(post("/api/superadmin/users")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ikinci-sa@test.dev\",\"username\":null,\"password\":\"sifre12345\",\"role\":\"SUPER_ADMIN\",\"restaurantIds\":[]}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/superadmin/users/" + other)
                        .header("Authorization", auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SUPER_ADMIN_NOT_DELETABLE"));
    }

    @Test
    void bulkDisableReportsPerUserFailures() throws Exception {
        String a = createUser("toplu-a@test.dev");
        String b = createUser("toplu-b@test.dev");
        String self = firstId(mvc.perform(
                        get("/api/superadmin/users").param("q", "superadmin@").header("Authorization", auth))
                .andReturn()
                .getResponse()
                .getContentAsString());

        mvc.perform(post("/api/superadmin/users/bulk")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[\"%s\",\"%s\",\"%s\"],\"action\":\"DISABLE\"}".formatted(a, b, self)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.succeeded").value(2))
                .andExpect(jsonPath("$.failures.length()").value(1))
                .andExpect(jsonPath("$.failures[0].code").value("CANNOT_DISABLE_SELF"));
    }

    @Test
    void bulkAddRestaurantAddsMembership() throws Exception {
        String restaurantId = createRestaurant("Toplu Atama", "toplu-atama");
        String a = createUser("atama-a@test.dev");
        mvc.perform(post("/api/superadmin/users/bulk")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[\"%s\"],\"action\":\"ADD_RESTAURANT\",\"restaurantId\":\"%s\"}"
                                .formatted(a, restaurantId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.succeeded").value(1));
        mvc.perform(get("/api/superadmin/restaurants").header("Authorization", auth))
                .andExpect(jsonPath("$[?(@.slug=='toplu-atama')].adminCount").value(hasItem(1)));
    }

    @Test
    void bulkAddRestaurantRequiresRestaurantId() throws Exception {
        String a = createUser("atama-b@test.dev");
        mvc.perform(post("/api/superadmin/users/bulk")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[\"%s\"],\"action\":\"ADD_RESTAURANT\"}".formatted(a)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    // ---- Menü yedeği ----

    @Test
    void backupIsAZipWithMenuJsonAndImages() throws Exception {
        String list = mvc.perform(get("/api/superadmin/restaurants").header("Authorization", auth))
                .andReturn()
                .getResponse()
                .getContentAsString();
        // Kayıt sırası: id, slug, name, ...
        var idMatcher = Pattern.compile("\"id\":\"([^\"]+)\",\"slug\":\"qir7-5imv\"").matcher(list);
        assertTrue(idMatcher.find(), list);
        String demoId = idMatcher.group(1);

        var started = mvc.perform(get("/api/superadmin/restaurants/{id}/backup", demoId).header("Authorization", auth))
                .andExpect(request().asyncStarted())
                .andReturn();
        var response = mvc.perform(asyncDispatch(started)).andExpect(status().isOk()).andReturn().getResponse();

        assertTrue(response.getHeader("Content-Disposition").contains("qir7-5imv-yedek-"), "dosya adı slug içermeli");
        Set<String> names = new HashSet<>();
        String menuJson = "";
        try (var zip = new ZipInputStream(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                names.add(e.getName());
                if (e.getName().equals("menu.json")) {
                    menuJson = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        assertTrue(names.contains("menu.json"));
        assertTrue(names.contains("OKU-BENI.txt"));
        assertTrue(names.stream().anyMatch(n -> n.startsWith("uploads/restaurants/")), "görseller de yedekte olmalı");
        assertTrue(menuJson.contains("qir7-5imv"), "menu.json restoranı içermeli");
        assertTrue(menuJson.contains("\"products\""), "ürünler yedekte olmalı");
    }
}
