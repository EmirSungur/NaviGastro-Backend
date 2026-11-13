package com.navigastro.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Kategori, ürün, etiket ve alerjen yönetimi: temel işlemler ve restoranlar arası veri yalıtımı.
 * Bir restorana ait kayıt, başka bir restoranın yolundan okunamaz, değiştirilemez, silinemez ya da bağlanamaz.
 */
@ExtendWith(ClearRateLimits.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TenantIsolationTests {

    private static final String OWN = "test-restoran";
    private static final String OTHER = "qir7-5imv";

    @Autowired MockMvc mvc;

    String admin;
    String superAdmin;

    @BeforeEach
    void logins() throws Exception {
        admin = login("testadmin", "test1234");
        superAdmin = login("superadmin", "superadmin123");
    }

    private String login(String identifier, String password) throws Exception {
        String res = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"%s\",\"password\":\"%s\"}".formatted(identifier, password)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return field(res, "token");
    }

    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        if (!m.find()) throw new IllegalStateException(json);
        return m.group(1);
    }

    private ResultActions call(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req, String token, String body)
            throws Exception {
        req = req.header("Authorization", "Bearer " + token);
        if (body != null) req = req.contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(req);
    }

    /** Kaydı oluşturur ve kimliğini döndürür. */
    private String create(String slug, String resource, String body, String token) throws Exception {
        String res = call(post("/api/admin/%s/%s".formatted(slug, resource)), token, body)
                .andExpect(status().is2xxSuccessful())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return field(res, "id");
    }

    private static final String CATEGORY = "{\"name\":{\"tr\":\"Yalıtım Kategorisi\"}}";
    private static final String TAG = "{\"name\":{\"tr\":\"Yalıtım Etiketi\"}}";
    private static final String ALLERGEN = "{\"name\":{\"tr\":\"Yalıtım Alerjeni\"}}";

    private static String product(String categoryId, String tagId, String allergenId) {
        return "{\"name\":{\"tr\":\"Yalıtım Ürünü\"},\"price\":10.5,\"categoryId\":%s,\"tagIds\":[%s],\"allergenIds\":[%s]}"
                .formatted(
                        categoryId == null ? "null" : "\"" + categoryId + "\"",
                        tagId == null ? "" : "\"" + tagId + "\"",
                        allergenId == null ? "" : "\"" + allergenId + "\"");
    }

    // ---- temel işlemler ----

    @Test
    void categoryLifecycle() throws Exception {
        String id = create(OWN, "categories", CATEGORY, admin);
        call(get("/api/admin/%s/categories".formatted(OWN)), admin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')].name.tr".formatted(id)).value("Yalıtım Kategorisi"));

        call(put("/api/admin/%s/categories/%s".formatted(OWN, id)), admin, "{\"name\":{\"tr\":\"Yeni Ad\"}}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name.tr").value("Yeni Ad"));

        call(delete("/api/admin/%s/categories/%s".formatted(OWN, id)), admin, null).andExpect(status().isOk());
        call(delete("/api/admin/%s/categories/%s".formatted(OWN, id)), admin, null).andExpect(status().isNotFound());
    }

    @Test
    void productRequiresNameAndPrice() throws Exception {
        call(post("/api/admin/%s/products".formatted(OWN)), admin, "{\"name\":{\"tr\":\"Fiyatsız\"}}").andExpect(status().isBadRequest());
        call(post("/api/admin/%s/products".formatted(OWN)), admin, "{\"price\":5}").andExpect(status().isBadRequest());
    }

    @Test
    void productLinksOwnCategoryTagAndAllergen() throws Exception {
        String cat = create(OWN, "categories", CATEGORY, admin);
        String tag = create(OWN, "tags", TAG, admin);
        String allergen = create(OWN, "allergens", ALLERGEN, admin);
        String id = create(OWN, "products", product(cat, tag, allergen), admin);

        call(put("/api/admin/%s/products/%s".formatted(OWN, id)), admin, product(cat, null, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tagIds.length()").value(0))
                .andExpect(jsonPath("$.allergenIds.length()").value(0));
    }

    // ---- yalıtım: başka restoranın yolundan kayda erişim ----

    @Test
    void recordsOfOneRestaurantAreInvisibleAndImmutableFromAnother() throws Exception {
        String cat = create(OWN, "categories", CATEGORY, admin);
        String tag = create(OWN, "tags", TAG, admin);
        String allergen = create(OWN, "allergens", ALLERGEN, admin);
        String prod = create(OWN, "products", product(cat, tag, allergen), admin);

        // Süper admin her restoranın yoluna girebilir; ama kimlik başka restorana ait olduğundan kayıt bulunamaz.
        String[][] targets = {
            {"categories", cat, CATEGORY},
            {"tags", tag, TAG},
            {"allergens", allergen, ALLERGEN},
            {"products", prod, product(null, null, null)},
        };
        for (String[] t : targets) {
            String path = "/api/admin/%s/%s/%s".formatted(OTHER, t[0], t[1]);
            call(put(path), superAdmin, t[2]).andExpect(status().isNotFound());
            call(delete(path), superAdmin, null).andExpect(status().isNotFound());
        }

        // Başka restoranın listesinde de görünmez
        for (String resource : new String[] {"categories", "tags", "allergens", "products"}) {
            call(get("/api/admin/%s/%s".formatted(OTHER, resource)), superAdmin, null)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.id in ['%s','%s','%s','%s'])]".formatted(cat, tag, allergen, prod)).isEmpty());
        }

        // Kendi restoranında hâlâ duruyor (başarısız silmeler dokunmadı)
        call(get("/api/admin/%s/products".formatted(OWN)), admin, null)
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(prod)).isNotEmpty());
    }

    @Test
    void productCannotBeLinkedToAnotherRestaurantsTagOrAllergen() throws Exception {
        String foreignTag = create(OTHER, "tags", TAG, superAdmin);
        String foreignAllergen = create(OTHER, "allergens", ALLERGEN, superAdmin);

        call(post("/api/admin/%s/products".formatted(OWN)), admin, product(null, foreignTag, null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TAGS"));
        call(post("/api/admin/%s/products".formatted(OWN)), admin, product(null, null, foreignAllergen))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ALLERGENS"));
    }

    @Test
    void productCannotBePlacedInAnotherRestaurantsCategory() throws Exception {
        String foreignCategory = create(OTHER, "categories", CATEGORY, superAdmin);
        call(post("/api/admin/%s/products".formatted(OWN)), admin, product(foreignCategory, null, null))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void reorderIgnoresOrRejectsForeignIds() throws Exception {
        String foreign = create(OTHER, "categories", CATEGORY, superAdmin);
        call(post("/api/admin/%s/categories/reorder".formatted(OWN)), admin, "{\"orderedIds\":[\"%s\"]}".formatted(foreign));
        // Sıralama çağrısı ne dönerse dönsün, yabancı kaydın sırası değişmemeli ve kayıt kendi restoranında kalmalı.
        call(get("/api/admin/%s/categories".formatted(OTHER)), superAdmin, null)
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(foreign)).isNotEmpty());
        call(get("/api/admin/%s/categories".formatted(OWN)), admin, null)
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(foreign)).isEmpty());
    }
}
