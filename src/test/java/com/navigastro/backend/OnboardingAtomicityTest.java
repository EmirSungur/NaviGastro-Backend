package com.navigastro.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Yeni müşteri akışının "hepsi ya da hiçbiri" davranışı. Bilerek @Transactional DEĞİL: test işlemi olsaydı
 * servis içindeki geri alma görünmez olurdu. Hata yolunda hiçbir şey yazılmaması gerektiği için test veritabanı kirlenmez.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OnboardingAtomicityTest {

    @Autowired MockMvc mvc;

    @Test
    void failedAdminCreationLeavesNoRestaurantBehind() throws Exception {
        String login = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"superadmin\",\"password\":\"superadmin123\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        var m = Pattern.compile("\"token\":\"([^\"]+)\"").matcher(login);
        if (!m.find()) throw new IllegalStateException(login);
        String auth = "Bearer " + m.group(1);

        // Yönetici e-postası zaten kullanımda: yönetici oluşturulamaz, restoran da oluşmamalı.
        mvc.perform(post("/api/superadmin/onboarding")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"restaurantName\":\"Yarim Kalmasin\",\"slug\":\"yarim-kalmasin\","
                                + "\"adminEmail\":\"test@navigastro.dev\",\"adminUsername\":null,\"adminPassword\":\"yonetici123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));

        mvc.perform(get("/api/menu/yarim-kalmasin")).andExpect(jsonPath("$.reason").value("not_found"));
    }
}
