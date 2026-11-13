package com.navigastro.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.navigastro.backend.security.Totp;
import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** İki aşamalı doğrulama: TOTP doğruluğu, kurulum, iki adımlı giriş, kurtarma kodları, tekrar kullanım ve kapatma. */
@ExtendWith(ClearRateLimits.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TwoFactorTests {

    private static final String PASSWORD = "test1234";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    String session;

    @BeforeEach
    void login() throws Exception {
        session = field(plainLogin().andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "token");
    }

    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        assertTrue(m.find(), json);
        return m.group(1);
    }

    private ResultActions plainLogin() throws Exception {
        return mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"testadmin\",\"password\":\"%s\"}".formatted(PASSWORD)));
    }

    private ResultActions account(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req, String body) throws Exception {
        req = req.header("Authorization", "Bearer " + session);
        if (body != null) req = req.contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(req);
    }

    private ResultActions secondStep(String challenge, String code) throws Exception {
        return mvc.perform(post("/api/auth/login/2fa")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"challenge\":\"%s\",\"code\":\"%s\"}".formatted(challenge, code)));
    }

    /** Kurulumu tamamlar; (gizli anahtar, kurtarma kodları) döndürür. */
    private String[] enable() throws Exception {
        String secret = field(account(post("/api/account/2fa/setup"), null).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "secret");
        String res = account(post("/api/account/2fa/enable"), "{\"code\":\"%s\"}".formatted(Totp.codeAt(secret, Instant.now())))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        Matcher m = Pattern.compile("\"([A-Z2-9]{5}-[A-Z2-9]{5})\"").matcher(res);
        java.util.List<String> codes = new java.util.ArrayList<>();
        while (m.find()) codes.add(m.group(1));
        assertEquals(8, codes.size());
        return new String[] {secret, codes.get(0), codes.get(1)};
    }

    @Test
    void generatesStandardCodes() {
        // RFC 6238 ek test vektörü (SHA-1, T=59 sn): 94287082 -> son 6 hane
        assertEquals("287082", Totp.codeAt("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", Instant.ofEpochSecond(59)));
        assertEquals("081804", Totp.codeAt("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", Instant.ofEpochSecond(1111111109)));
    }

    @Test
    void setupDoesNotEnableUntilCodeIsConfirmed() throws Exception {
        account(post("/api/account/2fa/setup"), null).andExpect(status().isOk()).andExpect(jsonPath("$.otpauthUrl").exists());
        account(get("/api/account/2fa"), null).andExpect(jsonPath("$.enabled").value(false));
        plainLogin().andExpect(status().isOk()).andExpect(jsonPath("$.token").exists()); // hâlâ tek adım
        account(post("/api/account/2fa/enable"), "{\"code\":\"000000\"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("TWO_FACTOR_INVALID"));
    }

    @Test
    void secretIsStoredEncrypted() throws Exception {
        String secret = enable()[0];
        String stored = jdbc.queryForObject("select totp_secret from users where email = 'test@navigastro.dev'", String.class);
        assertTrue(!stored.contains(secret) && !stored.equals(secret));
    }

    @Test
    void loginNeedsSecondStepOnceEnabled() throws Exception {
        String secret = enable()[0];

        String body = plainLogin().andExpect(status().isOk())
                .andExpect(jsonPath("$.twoFactorRequired").value(true))
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.role").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        String challenge = field(body, "challenge");

        // Doğrulama anahtarı oturum olarak kullanılamaz
        mvc.perform(get("/api/restaurants/me").header("Authorization", "Bearer " + challenge)).andExpect(status().isUnauthorized());

        secondStep(challenge, "000000").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("TWO_FACTOR_INVALID"));
        // Aynı 30 sn'lik adımdaki kod kurulumda zaten kullanıldı: tekrar kullanılamaz
        secondStep(challenge, Totp.codeAt(secret, Instant.now())).andExpect(status().isUnauthorized());
        // Bir sonraki adımın kodu geçerlidir (saat farkı toleransı)
        String next = Totp.codeAt(secret, Instant.now().plusSeconds(30));
        secondStep(challenge, next).andExpect(status().isOk()).andExpect(jsonPath("$.token").exists()).andExpect(jsonPath("$.twoFactorRequired").value(false));
    }

    @Test
    void invalidChallengeIsRejected() throws Exception {
        secondStep("bozuk.token.degeri", "123456").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("TWO_FACTOR_CHALLENGE_INVALID"));
        // Normal oturum anahtarı da doğrulama anahtarı yerine geçmez
        secondStep(session, "123456").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("TWO_FACTOR_CHALLENGE_INVALID"));
    }

    @Test
    void recoveryCodeWorksOnce() throws Exception {
        String[] data = enable();
        String recovery = data[1];

        String c1 = field(plainLogin().andReturn().getResponse().getContentAsString(), "challenge");
        secondStep(c1, recovery).andExpect(status().isOk()).andExpect(jsonPath("$.token").exists());

        String c2 = field(plainLogin().andReturn().getResponse().getContentAsString(), "challenge");
        secondStep(c2, recovery).andExpect(status().isUnauthorized());
        account(get("/api/account/2fa"), null).andExpect(jsonPath("$.recoveryCodesLeft").value(7));
    }

    @Test
    void repeatedWrongCodesLockTheSecondStep() throws Exception {
        enable();
        String challenge = field(plainLogin().andReturn().getResponse().getContentAsString(), "challenge");
        for (int i = 0; i < 5; i++) secondStep(challenge, "000000").andExpect(status().isUnauthorized());
        secondStep(challenge, "000000").andExpect(status().isTooManyRequests());
    }

    @Test
    void disableNeedsPasswordAndCode() throws Exception {
        String[] data = enable();
        account(post("/api/account/2fa/disable"), "{\"password\":\"yanlis\",\"code\":\"%s\"}".formatted(data[1])).andExpect(status().isBadRequest());
        account(post("/api/account/2fa/disable"), "{\"password\":\"%s\",\"code\":\"%s\"}".formatted(PASSWORD, data[1])).andExpect(status().isNoContent());
        account(get("/api/account/2fa"), null).andExpect(jsonPath("$.enabled").value(false));
        plainLogin().andExpect(jsonPath("$.token").exists());
    }

    @Test
    void superAdminCanResetSomeonesTwoFactor() throws Exception {
        enable();
        String admin = field(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"identifier\":\"superadmin\",\"password\":\"superadmin123\"}"))
                .andReturn().getResponse().getContentAsString(), "token");
        String userId = jdbc.queryForObject("select id::text from users where email = 'test@navigastro.dev'", String.class);
        mvc.perform(post("/api/superadmin/users/" + userId + "/two-factor/reset").header("Authorization", "Bearer " + admin)).andExpect(status().isNoContent());
        plainLogin().andExpect(jsonPath("$.token").exists());
        // Restoran yöneticisi bu uca erişemez
        account(post("/api/superadmin/users/" + userId + "/two-factor/reset"), null).andExpect(status().isForbidden());
    }
}
