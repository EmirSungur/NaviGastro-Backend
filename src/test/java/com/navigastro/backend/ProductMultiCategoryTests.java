package com.navigastro.backend;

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
import org.springframework.transaction.annotation.Transactional;

/** Bir ürün birden fazla kategoride bulunabilir. */
@ExtendWith(ClearRateLimits.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProductMultiCategoryTests {

    private static final String BASE = "/api/admin/test-restoran";

    @Autowired MockMvc mvc;
    String admin;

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

    private String id(String json) {
        return Pattern.compile("\"id\":\"([^\"]+)\"").matcher(json).results().findFirst().orElseThrow().group(1);
    }

    private String createCategory(String name) throws Exception {
        return id(mvc.perform(post(BASE + "/categories")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":{\"tr\":\"" + name + "\"}}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    private String body(String categoryIdsJson) {
        return "{\"name\":{\"tr\":\"Köfte\"},\"price\":120,\"categoryIds\":" + categoryIdsJson + "}";
    }

    @Test
    void productCanBelongToSeveralCategoriesAndBeReduced() throws Exception {
        String a = createCategory("Ana Yemek");
        String b = createCategory("Çocuk Menüsü");

        String res = mvc.perform(post(BASE + "/products")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("[\"" + a + "\",\"" + b + "\",\"" + a + "\"]")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryIds.length()").value(2))
                .andReturn()
                .getResponse()
                .getContentAsString();

        mvc.perform(put(BASE + "/products/" + id(res))
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("[\"" + b + "\"]")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryIds.length()").value(1))
                .andExpect(jsonPath("$.categoryIds[0]").value(b));

        mvc.perform(put(BASE + "/products/" + id(res))
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("[]")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryIds.length()").value(0));
    }

    private String bodyWithPrimary(String categoryIdsJson, String primaryId) {
        return "{\"name\":{\"tr\":\"Köfte\"},\"price\":120,\"categoryIds\":" + categoryIdsJson
                + ",\"primaryCategoryId\":" + (primaryId == null ? "null" : "\"" + primaryId + "\"") + "}";
    }

    @Test
    void primaryCategoryDefaultsToFirstAndCanBeChosen() throws Exception {
        String a = createCategory("Ana Yemek");
        String b = createCategory("Kampanya");

        // verilmezse istekteki ilk kategori ana olur
        String res = mvc.perform(post(BASE + "/products")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyWithPrimary("[\"" + a + "\",\"" + b + "\"]", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.primaryCategoryId").value(a))
                .andExpect(jsonPath("$.categoryIds[0]").value(a))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // ana kategori değiştirilebilir; yanıtta ana kategori listenin başında gelir
        mvc.perform(put(BASE + "/products/" + id(res))
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyWithPrimary("[\"" + a + "\",\"" + b + "\"]", b)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.primaryCategoryId").value(b))
                .andExpect(jsonPath("$.categoryIds[0]").value(b))
                .andExpect(jsonPath("$.categoryIds.length()").value(2));

        // ana kategori seçili kategorilerin dışındaysa reddedilir
        mvc.perform(put(BASE + "/products/" + id(res))
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyWithPrimary("[\"" + a + "\"]", b)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CATEGORY"));

        // kategori kalmayınca ana kategori de kalmaz
        mvc.perform(put(BASE + "/products/" + id(res))
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyWithPrimary("[]", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.primaryCategoryId").doesNotExist());
    }

    @Test
    void unknownCategoryIsRejected() throws Exception {
        mvc.perform(post(BASE + "/products")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("[\"00000000-0000-0000-0000-000000000001\"]")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CATEGORY"));
    }
}
