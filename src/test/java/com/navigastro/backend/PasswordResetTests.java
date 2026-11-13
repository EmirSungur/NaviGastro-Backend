package com.navigastro.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.navigastro.backend.entity.User;
import com.navigastro.backend.entity.UserRole;
import com.navigastro.backend.repository.UserRepository;
import com.navigastro.backend.service.MailService;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Şifre sıfırlama: bağlantı akışı, tek kullanım, süre, hesap sızdırmama, oturum geçersizleştirme ve kalıcı giriş kilidi. */
@ExtendWith(ClearRateLimits.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PasswordResetTests {

    private static final String EMAIL = "sifre-unuttu@test.dev";

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired JdbcTemplate jdbc;
    @Autowired jakarta.persistence.EntityManager entityManager;
    @MockitoBean MailService mail;

    User user;

    @BeforeEach
    void createUser() {
        user = new User();
        user.setEmail(EMAIL);
        user.setPasswordHash(encoder.encode("eskisifre123"));
        user.setRole(UserRole.RESTAURANT_ADMIN);
        users.save(user);
    }

    private void forgot(String email) throws Exception {
        mvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\"}".formatted(email)))
                .andExpect(status().isNoContent());
    }

    /** JPA yazımları aynı işlemde bekler: JDBC ile okumadan/değiştirmeden önce veritabanına yazılır. */
    private void flush() {
        entityManager.flush();
    }

    private String lastToken() {
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(mail, org.mockito.Mockito.atLeastOnce()).send(eq(EMAIL), any(), body.capture());
        Matcher m = Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(body.getValue());
        assertTrue(m.find(), "e-postada sıfırlama bağlantısı olmalı");
        return m.group(1);
    }

    private org.springframework.test.web.servlet.ResultActions reset(String token, String password) throws Exception {
        return mvc.perform(post("/api/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"%s\",\"newPassword\":\"%s\"}".formatted(token, password)));
    }

    private org.springframework.test.web.servlet.ResultActions login(String password) throws Exception {
        return mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"%s\",\"password\":\"%s\"}".formatted(EMAIL, password)));
    }

    private String tokenOf(org.springframework.test.web.servlet.ResultActions login) throws Exception {
        Matcher m = Pattern.compile("\"token\":\"([^\"]+)\"").matcher(login.andReturn().getResponse().getContentAsString());
        assertTrue(m.find());
        return m.group(1);
    }

    @Test
    void unknownAndInactiveAccountsGetTheSameSilentAnswerAndNoMail() throws Exception {
        forgot("yok@test.dev");
        user.setActive(false);
        users.save(user);
        forgot(EMAIL);
        verify(mail, never()).send(any(), any(), any());
    }

    @Test
    void linkResetsPasswordOnceAndOldPasswordStopsWorking() throws Exception {
        forgot(EMAIL);
        String token = lastToken();

        reset(token, "yenisifre123").andExpect(status().isNoContent());
        login("yenisifre123").andExpect(status().isOk());
        login("eskisifre123").andExpect(status().isUnauthorized());

        // Aynı bağlantı ikinci kez kullanılamaz
        reset(token, "baskasifre123").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PASSWORD_RESET_INVALID"));
    }

    @Test
    void rawTokenIsNeverStored() throws Exception {
        forgot(EMAIL);
        String token = lastToken();
        flush();
        Integer raw = jdbc.queryForObject("select count(*) from password_reset_tokens where token_hash = ?", Integer.class, token);
        assertEquals(0, raw);
        assertEquals(1, jdbc.queryForObject("select count(*) from password_reset_tokens", Integer.class));
    }

    @Test
    void invalidExpiredAndWeakPasswordAreRejected() throws Exception {
        reset("yanlis-token", "yenisifre123").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PASSWORD_RESET_INVALID"));

        forgot(EMAIL);
        String token = lastToken();
        reset(token, "kisa").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PASSWORD_TOO_SHORT"));

        flush();
        jdbc.update("update password_reset_tokens set expires_at = now() - interval '1 minute'");
        entityManager.clear(); // JDBC değişikliği JPA önbelleğinde görünsün
        reset(token, "yenisifre123").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PASSWORD_RESET_INVALID"));
    }

    @Test
    void newRequestInvalidatesThePreviousLink() throws Exception {
        forgot(EMAIL);
        String first = lastToken();
        org.mockito.Mockito.clearInvocations(mail);
        forgot(EMAIL);
        String second = lastToken();
        reset(first, "yenisifre123").andExpect(status().isBadRequest());
        reset(second, "yenisifre123").andExpect(status().isNoContent());
    }

    @Test
    void sessionsIssuedBeforeThePasswordChangeStopWorking() throws Exception {
        String oldSession = tokenOf(login("eskisifre123").andExpect(status().isOk()));
        mvc.perform(get("/api/restaurants/me").header("Authorization", "Bearer " + oldSession)).andExpect(status().isOk());

        Thread.sleep(1100); // JWT saniye hassasiyetinde: değişiklik anı, eski anahtarın verildiği saniyeden sonra olmalı
        forgot(EMAIL);
        reset(lastToken(), "yenisifre123").andExpect(status().isNoContent());

        mvc.perform(get("/api/restaurants/me").header("Authorization", "Bearer " + oldSession)).andExpect(status().isUnauthorized());
        String newSession = tokenOf(login("yenisifre123").andExpect(status().isOk()));
        mvc.perform(get("/api/restaurants/me").header("Authorization", "Bearer " + newSession)).andExpect(status().isOk());
    }

    @Test
    void forgotPasswordIsLimitedPerEmail() throws Exception {
        for (int i = 0; i < 5; i++) forgot(EMAIL);
        verify(mail, times(3)).send(eq(EMAIL), any(), any()); // saatte en çok 3 e-posta, fazlası sessizce yok sayılır
    }

    @Test
    void loginLockIsKeptInTheDatabaseAndSurvivesUntilCleared() throws Exception {
        for (int i = 0; i < 5; i++) login("yanlis-sifre").andExpect(status().isUnauthorized());
        assertEquals(5, jdbc.queryForObject("select hits from rate_limits where key = 'login:" + EMAIL + "'", Integer.class));

        // Kilit doğru şifreyi de engeller
        login("eskisifre123").andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("TOO_MANY_LOGIN_ATTEMPTS"));

        // Sıfırlanınca (şifre yenileme ya da pencerenin dolması) giriş yeniden açılır
        forgot(EMAIL);
        reset(lastToken(), "yenisifre123").andExpect(status().isNoContent());
        login("yenisifre123").andExpect(status().isOk());
    }
}
