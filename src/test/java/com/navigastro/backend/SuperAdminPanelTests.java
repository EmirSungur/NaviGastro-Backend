package com.navigastro.backend;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** @Transactional: test verisi geri alınır. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SuperAdminPanelTests {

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

    private static String restaurantJson(String name, String slug) {
        return "{\"name\":\"%s\",\"slug\":%s}".formatted(name, slug == null ? "null" : "\"" + slug + "\"");
    }

    @Test
    void usersListShowsDefaultPasswordFlagAndLastLogin() throws Exception {
        mvc.perform(get("/api/superadmin/users").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.email=='superadmin@navigastro.dev')].defaultPassword").value(hasItem(true)))
                .andExpect(jsonPath("$.items[?(@.email=='superadmin@navigastro.dev')].lastLoginAt").exists());
    }

    @Test
    void restaurantListHasCounts() throws Exception {
        mvc.perform(get("/api/superadmin/restaurants").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.slug=='qir7-5imv')].adminCount").value(hasItem(1)))
                .andExpect(jsonPath("$[?(@.slug=='qir7-5imv')].productCount").exists());
    }

    @Test
    void createRestaurantWithoutSlugGetsReadableSlug() throws Exception {
        mvc.perform(post("/api/superadmin/restaurants")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(restaurantJson("Yeni Restoran", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Yeni Restoran"))
                .andExpect(jsonPath("$.slug").value("yeni-restoran"));
    }

    @Test
    void createRestaurantRejectsInvalidAndDuplicateSlug() throws Exception {
        mvc.perform(post("/api/superadmin/restaurants")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(restaurantJson("X", "Gecersiz Slug!")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/superadmin/restaurants")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(restaurantJson("X", "test-restoran")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SLUG_TAKEN"))
                .andExpect(jsonPath("$.params.slug").value("test-restoran"));
    }

    @Test
    void updateRestaurantChangesNameAndSlug() throws Exception {
        String created = mvc.perform(post("/api/superadmin/restaurants")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(restaurantJson("Eski Ad", "eski-ad")))
                .andReturn()
                .getResponse()
                .getContentAsString();
        var m = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(created);
        if (!m.find()) throw new IllegalStateException(created);

        mvc.perform(put("/api/superadmin/restaurants/" + m.group(1))
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(restaurantJson("Yeni Ad", "yeni-ad")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Yeni Ad"))
                .andExpect(jsonPath("$.slug").value("yeni-ad"));
    }

    @Test
    void shortPasswordIsRejected() throws Exception {
        mvc.perform(post("/api/superadmin/users")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"kisa@test.dev\",\"password\":\"abc\",\"role\":\"RESTAURANT_ADMIN\",\"restaurantIds\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PASSWORD_TOO_SHORT"))
                .andExpect(jsonPath("$.params.min").value(8));
    }

    @Test
    void invalidUsernameIsRejectedWithBadRequestNotServerError() throws Exception {
        for (String bad : new String[] {"demo-gorsel", "ab", "bosluk var", "çğş_user", "x".repeat(33)}) {
            mvc.perform(post("/api/superadmin/users")
                            .header("Authorization", auth)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"gecersiz@test.dev\",\"username\":\"%s\",\"password\":\"yeterince-uzun\",\"role\":\"RESTAURANT_ADMIN\",\"restaurantIds\":[]}"
                                    .formatted(bad)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("USERNAME_INVALID"));
        }
    }

    @Test
    void validUsernameWithDotAndUnderscoreIsAccepted() throws Exception {
        mvc.perform(post("/api/superadmin/users")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"gecerli@test.dev\",\"username\":\"Demo_User.1\",\"password\":\"yeterince-uzun\",\"role\":\"RESTAURANT_ADMIN\",\"restaurantIds\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("Demo_User.1"));
    }

    private String createRestaurant(String name, String slug) throws Exception {
        String res = mvc.perform(post("/api/superadmin/restaurants")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(restaurantJson(name, slug)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        var m = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(res);
        if (!m.find()) throw new IllegalStateException(res);
        return m.group(1);
    }

    private String createUser(String email, String password) throws Exception {
        String res = mvc.perform(post("/api/superadmin/users")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"username\":null,\"password\":\"%s\",\"role\":\"RESTAURANT_ADMIN\",\"restaurantIds\":[]}"
                                .formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        var m = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(res);
        if (!m.find()) throw new IllegalStateException(res);
        return m.group(1);
    }

    @Test
    void statsReturnsTotals() throws Exception {
        mvc.perform(get("/api/superadmin/stats").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restaurants").isNumber())
                .andExpect(jsonPath("$.products").isNumber())
                .andExpect(jsonPath("$.defaultPasswordAccounts").isNumber());
    }

    @Test
    void usersListSupportsPagingSearchAndSort() throws Exception {
        mvc.perform(get("/api/superadmin/users").param("size", "1").param("page", "0").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.total").isNumber());
        mvc.perform(get("/api/superadmin/users").param("q", "testadmin").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].email").value("test@navigastro.dev"));
        mvc.perform(get("/api/superadmin/users")
                        .param("role", "SUPER_ADMIN")
                        .param("sort", "email")
                        .param("dir", "desc")
                        .header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].role").value("SUPER_ADMIN"));
    }

    @Test
    void deactivatedUserCannotLogIn() throws Exception {
        String id = createUser("pasif@test.dev", "pasif12345");
        mvc.perform(put("/api/superadmin/users/" + id + "/active")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"pasif@test.dev\",\"password\":\"pasif12345\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void cannotDeactivateSelfOrLastSuperAdmin() throws Exception {
        String res = mvc.perform(get("/api/superadmin/users").param("q", "superadmin@").header("Authorization", auth))
                .andReturn()
                .getResponse()
                .getContentAsString();
        var m = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(res);
        if (!m.find()) throw new IllegalStateException(res);
        mvc.perform(put("/api/superadmin/users/" + m.group(1) + "/active")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void inactiveRestaurantMenuIsClosed() throws Exception {
        String id = createRestaurant("Pasif Restoran", "pasif-restoran");
        mvc.perform(put("/api/superadmin/restaurants/" + id + "/active")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(get("/api/menu/pasif-restoran"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(false))
                .andExpect(jsonPath("$.reason").value("inactive"));
    }

    @Test
    void setRestaurantAdminsReplacesMembers() throws Exception {
        String restaurantId = createRestaurant("Atama Restoranı", "atama-restorani");
        String userId = createUser("atanan@test.dev", "atanan12345");
        mvc.perform(put("/api/superadmin/restaurants/" + restaurantId + "/admins")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[\"" + userId + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adminCount").value(1))
                .andExpect(jsonPath("$.admins[0].email").value("atanan@test.dev"));
        mvc.perform(put("/api/superadmin/restaurants/" + restaurantId + "/admins")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[]}"))
                .andExpect(jsonPath("$.adminCount").value(0));
    }

    @Test
    void deleteRestaurantRequiresExactSlug() throws Exception {
        String id = createRestaurant("Silinecek", "silinecek-restoran");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/superadmin/restaurants/" + id)
                        .param("confirm", "yanlis")
                        .header("Authorization", auth))
                .andExpect(status().isBadRequest());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/superadmin/restaurants/" + id)
                        .param("confirm", "silinecek-restoran")
                        .header("Authorization", auth))
                .andExpect(status().isOk());
        mvc.perform(get("/api/menu/silinecek-restoran"))
                .andExpect(jsonPath("$.reason").value("not_found"));
    }
}
