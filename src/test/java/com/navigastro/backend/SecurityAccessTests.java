package com.navigastro.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Gerçek Postgres + Flyway seed verisine (testadmin, superadmin, test-restoran, qir7-5imv) karşı çalışır. */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityAccessTests {

    @Autowired MockMvc mvc;

    private String login(String identifier, String password) throws Exception {
        String body = creds(identifier, password);
        String res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        var m = java.util.regex.Pattern.compile("\"token\"\s*:\s*\"([^\"]+)\"").matcher(res);
        if (!m.find()) throw new IllegalStateException(res);
        return m.group(1);
    }

    private static String creds(String identifier, String password) {
        return "{\"identifier\":\"%s\",\"password\":\"%s\"}".formatted(identifier, password);
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    void adminEndpointWithoutTokenIsUnauthorized() throws Exception {
        mvc.perform(get("/api/admin/test-restoran/products")).andExpect(status().isUnauthorized());
    }

    @Test
    void invalidTokenIsUnauthorized() throws Exception {
        mvc.perform(get("/api/admin/test-restoran/products").header("Authorization", "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordIsUnauthorizedWithGenericMessage() throws Exception {
        String body = creds("testadmin", "yanlis");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void adminCanAccessOwnRestaurant() throws Exception {
        String token = login("testadmin", "test1234");
        mvc.perform(get("/api/admin/test-restoran/products").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
    }

    @Test
    void adminCannotAccessAnotherRestaurant() throws Exception {
        String token = login("testadmin", "test1234");
        mvc.perform(get("/api/admin/qir7-5imv/products").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
    }

    @Test
    void restaurantAdminCannotCallSuperAdminEndpoints() throws Exception {
        String token = login("testadmin", "test1234");
        mvc.perform(get("/api/superadmin/users").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
    }

    @Test
    void superAdminCanListUsersAndAccessAnyRestaurant() throws Exception {
        String token = login("superadmin", "superadmin123");
        mvc.perform(get("/api/superadmin/users").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/qir7-5imv/products").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
    }

    @Test
    void publicMenuWithWrongTokenIsRejectedWithoutLeakingData() throws Exception {
        mvc.perform(get("/api/menu/qir7-5imv").param("t", "yanlis-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(false))
                .andExpect(jsonPath("$.reason").value("invalid_token"))
                .andExpect(jsonPath("$.products").doesNotExist());
    }

    @Test
    void loginIsLockedAfterRepeatedFailures() throws Exception {
        String body = creds("kilit-testi-kullanici", "x");
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void loginTellsTokenLifetimeAndSettingsCarryQrRule() throws Exception {
        String body = creds("testadmin", "test1234");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresInSeconds").value(720 * 60));

        // Süper admin her restorana erişir; demo restoranın ayarları seed ile gelir.
        String token = login("superadmin", "superadmin123");
        mvc.perform(get("/api/admin/qir7-5imv/settings").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.qrCanRegenerate").isBoolean());
    }

    @Test
    void publicConfigExposesLimitsWithoutAuthentication() throws Exception {
        mvc.perform(get("/api/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxImageBytes").value(5242880))
                .andExpect(jsonPath("$.passwordMinLength").value(8));
    }
}
