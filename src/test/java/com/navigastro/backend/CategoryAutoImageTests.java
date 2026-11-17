package com.navigastro.backend;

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
import org.springframework.transaction.annotation.Transactional;

/** Kategori görseli ürün fotoğraflarından otomatik oluşturulabilir (autoImage). */
@ExtendWith(ClearRateLimits.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CategoryAutoImageTests {

    private static final String CATEGORIES = "/api/admin/test-restoran/categories";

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

    private String create(String extra) throws Exception {
        return mvc.perform(post(CATEGORIES)
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":{\"tr\":\"Kampanyalı\"}" + extra + "}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    @Test
    void autoImageIsOffByDefault() throws Exception {
        String res = create("");
        org.junit.jupiter.api.Assertions.assertTrue(res.contains("\"autoImage\":false"), res);
    }

    @Test
    void autoImageCanBeTurnedOnAndOff() throws Exception {
        String res = create(",\"autoImage\":true");
        org.junit.jupiter.api.Assertions.assertTrue(res.contains("\"autoImage\":true"), res);
        String id = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(res).results().findFirst().orElseThrow().group(1);

        mvc.perform(put(CATEGORIES + "/" + id)
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":{\"tr\":\"Kampanyalı\"},\"autoImage\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autoImage").value(false));

        // autoImage gönderilmezse mevcut değer korunur
        mvc.perform(put(CATEGORIES + "/" + id)
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":{\"tr\":\"Kampanyalı\"},\"autoImage\":true}"))
                .andExpect(status().isOk());
        mvc.perform(put(CATEGORIES + "/" + id)
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":{\"tr\":\"Kampanyalı\",\"en\":\"Offers\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autoImage").value(true));

        mvc.perform(get(CATEGORIES).header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());
    }
}
