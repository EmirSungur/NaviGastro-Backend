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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** "Bugün tükendi" işareti ve zamanlı fiyat (ör. happy hour). */
@ExtendWith(ClearRateLimits.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProductAvailabilityTests {

    private static final String PRODUCTS = "/api/admin/test-restoran/products";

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

    private ResultActions create(String extra) throws Exception {
        return mvc.perform(post(PRODUCTS)
                .header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":{\"tr\":\"Çorba\"},\"price\":80" + extra + "}"));
    }

    @Test
    void newProductIsInStockWithoutTimedPrice() throws Exception {
        create("").andExpect(status().isOk())
                .andExpect(jsonPath("$.isSoldOut").value(false))
                .andExpect(jsonPath("$.timedPrice").doesNotExist());
    }

    @Test
    void soldOutFlagIsSavedAndCleared() throws Exception {
        String res = create(",\"isSoldOut\":true").andExpect(status().isOk()).andExpect(jsonPath("$.isSoldOut").value(true)).andReturn().getResponse().getContentAsString();
        String id = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(res).results().findFirst().orElseThrow().group(1);
        mvc.perform(put(PRODUCTS + "/" + id)
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":{\"tr\":\"Çorba\"},\"price\":80,\"isSoldOut\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSoldOut").value(false));
    }

    @Test
    void timedPriceIsSavedAndCanBeRemoved() throws Exception {
        String res = create(",\"timedPrice\":60,\"timedStart\":\"15:00\",\"timedEnd\":\"18:00\"")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timedPrice").value(60))
                .andExpect(jsonPath("$.timedStart").value("15:00"))
                .andExpect(jsonPath("$.timedEnd").value("18:00"))
                .andReturn().getResponse().getContentAsString();
        String id = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(res).results().findFirst().orElseThrow().group(1);
        mvc.perform(put(PRODUCTS + "/" + id)
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":{\"tr\":\"Çorba\"},\"price\":80}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timedPrice").doesNotExist())
                .andExpect(jsonPath("$.timedStart").doesNotExist());
    }

    @Test
    void overnightRangeIsAllowed() throws Exception {
        create(",\"timedPrice\":60,\"timedStart\":\"22:00\",\"timedEnd\":\"02:00\"").andExpect(status().isOk());
    }

    @Test
    void invalidTimedPriceIsRejected() throws Exception {
        String[] bad = {
            ",\"timedPrice\":60",                                              // saatler eksik
            ",\"timedStart\":\"15:00\",\"timedEnd\":\"18:00\"",                  // fiyat eksik
            ",\"timedPrice\":90,\"timedStart\":\"15:00\",\"timedEnd\":\"18:00\"", // normalden pahalı
            ",\"timedPrice\":80,\"timedStart\":\"15:00\",\"timedEnd\":\"18:00\"", // normalle aynı
            ",\"timedPrice\":60,\"timedStart\":\"15:00\",\"timedEnd\":\"15:00\"", // aralık boş
            ",\"timedPrice\":60,\"timedStart\":\"25:00\",\"timedEnd\":\"18:00\"", // geçersiz saat
        };
        for (String extra : bad) {
            create(extra).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_TIMED_PRICE"));
        }
    }
}
