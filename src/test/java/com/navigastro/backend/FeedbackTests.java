package com.navigastro.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/** Değerlendirme: ayar doğrulaması, sebep kuralı, personel, token, hız sınırı. Test profilinde SMTP yok: mail log'a yazılır. */
@ExtendWith(ClearRateLimits.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FeedbackTests {

    private static final String SLUG = "qir7-5imv";

    @Autowired MockMvc mvc;

    private String auth;
    private String token;

    @BeforeEach
    void setUp() throws Exception {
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

        String settings = mvc.perform(get("/api/admin/" + SLUG + "/settings").header("Authorization", auth))
                .andReturn()
                .getResponse()
                .getContentAsString();
        var t = Pattern.compile("\"qrToken\":\"([^\"]+)\"").matcher(settings);
        if (!t.find()) throw new IllegalStateException(settings);
        token = t.group(1);
    }

    /** Hız sınırı testler arasında karışmasın diye her test kendi IP'siyle gelir. */
    private static RequestPostProcessor ip(String addr) {
        return req -> {
            req.setRemoteAddr(addr);
            return req;
        };
    }

    private void enable(String email) throws Exception {
        mvc.perform(put("/api/admin/" + SLUG + "/settings")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedbackByEmail\":true,\"feedbackEmail\":%s}"
                                .formatted(email == null ? "null" : "\"" + email + "\"")))
                .andExpect(status().isOk());
    }

    private String staffId(String name) throws Exception {
        String res = mvc.perform(post("/api/admin/" + SLUG + "/staff")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"%s\",\"photoUrl\":null}".formatted(name)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        var m = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(res);
        if (!m.find()) throw new IllegalStateException(res);
        return m.group(1);
    }

    private static String body(String table, String staffId, int service, int food, int speed, String comment) {
        return "{\"tableNumber\":\"%s\",\"staffId\":%s,\"serviceRating\":%d,\"foodRating\":%d,\"speedRating\":%d,\"comment\":%s}"
                .formatted(
                        table,
                        staffId == null ? "null" : "\"" + staffId + "\"",
                        service,
                        food,
                        speed,
                        comment == null ? "null" : "\"" + comment + "\"");
    }

    private org.springframework.test.web.servlet.ResultActions send(String ip, String t, String json) throws Exception {
        return mvc.perform(post("/api/menu/" + SLUG + "/feedback")
                .param("t", t)
                .with(ip(ip))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    @Test
    void feedbackIsRejectedWhileDisabled() throws Exception {
        send("10.1.0.1", token, body("5", null, 5, 5, 5, null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FEEDBACK_DISABLED"));
    }

    @Test
    void enablingRequiresValidEmail() throws Exception {
        mvc.perform(put("/api/admin/" + SLUG + "/settings")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedbackByEmail\":true,\"feedbackEmail\":null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FEEDBACK_EMAIL_REQUIRED"));
        mvc.perform(put("/api/admin/" + SLUG + "/settings")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedbackByEmail\":true,\"feedbackEmail\":\"gecersiz\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FEEDBACK_EMAIL_INVALID"));
    }

    @Test
    void highRatingsNeedNoReason() throws Exception {
        enable("yonetici@test.dev");
        send("10.1.0.2", token, body("12", null, 5, 4, 4, null)).andExpect(status().isOk());
    }

    @Test
    void threeStarsIsNeutralAndNeedsNoReason() throws Exception {
        enable("yonetici@test.dev");
        send("10.1.0.10", token, body("12", null, 3, 3, 3, null)).andExpect(status().isOk());
    }

    @Test
    void lowRatingRequiresReason() throws Exception {
        enable("yonetici@test.dev");
        send("10.1.0.3", token, body("12", null, 5, 2, 5, null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FEEDBACK_REASON_REQUIRED"));
        send("10.1.0.3", token, body("12", null, 5, 2, 5, "   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FEEDBACK_REASON_REQUIRED"));
        send("10.1.0.3", token, body("12", null, 5, 2, 5, "Yemek soğuktu"))
                .andExpect(status().isOk());
    }

    @Test
    void quickReasonsSatisfyTheRuleAndUnknownOnesAreRejected() throws Exception {
        enable("yonetici@test.dev");
        String withReasons = "{\"tableNumber\":\"A4\",\"staffId\":null,\"serviceRating\":2,\"foodRating\":5,\"speedRating\":5,\"comment\":null,\"reasons\":[\"slow_service\",\"cold_food\"]}";
        send("10.1.0.8", token, withReasons).andExpect(status().isOk());
        String unknown = withReasons.replace("cold_food", "nope");
        send("10.1.0.8", token, unknown).andExpect(status().isBadRequest());
        String emptyReasons = withReasons.replace("[\"slow_service\",\"cold_food\"]", "[]");
        send("10.1.0.8", token, emptyReasons)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FEEDBACK_REASON_REQUIRED"));
    }

    @Test
    void managerCanCustomizeReasons() throws Exception {
        mvc.perform(put("/api/admin/" + SLUG + "/settings")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedbackByEmail\":true,\"feedbackEmail\":\"yonetici@test.dev\","
                                + "\"feedbackReasons\":[{\"id\":\"parking\",\"name\":{\"tr\":\"Otopark sorunluydu\",\"en\":\"Parking was hard\"}}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feedbackReasons.length()").value(1))
                .andExpect(jsonPath("$.feedbackReasons[0].id").value("parking"));

        mvc.perform(get("/api/menu/" + SLUG).param("t", token))
                .andExpect(jsonPath("$.settings.feedbackReasons[0].name.tr").value("Otopark sorunluydu"));

        String low = "{\"tableNumber\":\"3\",\"staffId\":null,\"serviceRating\":1,\"foodRating\":5,\"speedRating\":5,\"comment\":null,\"reasons\":[\"%s\"]}";
        send("10.1.0.9", token, low.formatted("parking")).andExpect(status().isOk());
        // Yönetici listeyi değiştirdi: varsayılan sebepler artık geçersiz.
        send("10.1.0.9", token, low.formatted("cold_food"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FEEDBACK_REASON_INVALID"));
    }

    @Test
    void defaultReasonsAreGroupedByRatingArea() throws Exception {
        mvc.perform(get("/api/menu/" + SLUG).param("t", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settings.feedbackReasons[?(@.id=='cold_food')].category").value(org.hamcrest.Matchers.hasItem("food")))
                .andExpect(jsonPath("$.settings.feedbackReasons[?(@.id=='slow_service')].category").value(org.hamcrest.Matchers.hasItem("speed")))
                .andExpect(jsonPath("$.settings.feedbackReasons[?(@.id=='wrong_order')].category").value(org.hamcrest.Matchers.hasItem("service")));
    }

    @Test
    void reasonCategoryIsStoredAndValidated() throws Exception {
        mvc.perform(put("/api/admin/" + SLUG + "/settings")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedbackReasons\":[{\"id\":\"p\",\"category\":\"speed\",\"name\":{\"tr\":\"Bekleme uzundu\"}}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feedbackReasons[0].category").value("speed"));
        mvc.perform(put("/api/admin/" + SLUG + "/settings")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedbackReasons\":[{\"id\":\"p\",\"category\":\"nope\",\"name\":{\"tr\":\"X\"}}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FEEDBACK_REASON_INVALID"));
    }

    @Test
    void customReasonsAreValidated() throws Exception {
        mvc.perform(put("/api/admin/" + SLUG + "/settings")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedbackReasons\":[{\"id\":\"x\",\"name\":{\"en\":\"Only English\"}}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FEEDBACK_REASON_INVALID"));
    }

    @Test
    void staffMustBeChosenWhenListed() throws Exception {
        enable("yonetici@test.dev");
        String ayse = staffId("Ayşe Yılmaz");
        send("10.1.0.4", token, body("3", null, 5, 5, 5, null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FEEDBACK_STAFF_REQUIRED"));
        send("10.1.0.4", token, body("3", "00000000-0000-0000-0000-000000000000", 5, 5, 5, null))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("STAFF_NOT_FOUND"));
        send("10.1.0.4", token, body("3", ayse, 5, 5, 5, null)).andExpect(status().isOk());
    }

    @Test
    void wrongQrTokenIsForbidden() throws Exception {
        enable("yonetici@test.dev");
        send("10.1.0.5", "yanlis", body("5", null, 5, 5, 5, null))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FEEDBACK_INVALID_TOKEN"));
    }

    @Test
    void ratingsOutOfRangeAreRejected() throws Exception {
        enable("yonetici@test.dev");
        send("10.1.0.6", token, body("5", null, 6, 5, 5, null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void sameClientIsRateLimited() throws Exception {
        enable("yonetici@test.dev");
        for (int i = 0; i < 5; i++) {
            send("10.1.0.7", token, body("5", null, 5, 5, 5, null)).andExpect(status().isOk());
        }
        send("10.1.0.7", token, body("5", null, 5, 5, 5, null))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("FEEDBACK_RATE_LIMITED"));
    }

    @Test
    void publicMenuExposesStaffOnlyWhenEnabledAndNeverTheEmail() throws Exception {
        String before = mvc.perform(get("/api/menu/" + SLUG).param("t", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settings.feedbackByEmail").value(false))
                .andReturn()
                .getResponse()
                .getContentAsString();
        org.junit.jupiter.api.Assertions.assertFalse(before.contains("yonetici@test.dev"));

        enable("yonetici@test.dev");
        staffId("Mehmet Demir");
        String after = mvc.perform(get("/api/menu/" + SLUG).param("t", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settings.feedbackByEmail").value(true))
                .andExpect(jsonPath("$.staff[0].fullName").value("Mehmet Demir"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        org.junit.jupiter.api.Assertions.assertFalse(after.contains("yonetici@test.dev"));
    }
}
