package com.navigastro.backend.config;

import com.navigastro.backend.entity.User;
import com.navigastro.backend.entity.UserRole;
import com.navigastro.backend.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Yalnızca "prod" profilinde, her açılışta:
 *
 * <ol>
 *   <li>İlk kurulumda BOOTSTRAP_ADMIN_EMAIL/BOOTSTRAP_ADMIN_PASSWORD verildiyse ve aktif süper admin
 *       yoksa gerçek bir süper admin hesabı oluşturur.
 *   <li>Migration ile gelen, şifresi herkesin bildiği hesapları (testadmin, superadmin) devre dışı bırakır.
 *   <li>Bunun sonucunda hiç aktif süper admin kalmayacaksa uygulamayı başlatmaz (panelden kilitlenmeyi önler).
 * </ol>
 */
@Component
@Profile("prod")
@Slf4j
public class ProdBootstrap implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String bootstrapEmail;
    private final String bootstrapPassword;
    private final int minPassword;

    public ProdBootstrap(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${navigastro.bootstrap.admin-email:}") String bootstrapEmail,
            @Value("${navigastro.bootstrap.admin-password:}") String bootstrapPassword,
            AppLimits limits) {
        this.minPassword = limits.passwordMinLength();
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.bootstrapEmail = bootstrapEmail.trim().toLowerCase();
        this.bootstrapPassword = bootstrapPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        createBootstrapAdminIfNeeded();
        disableDefaultPasswordAccounts();

        if (userRepository.countByRoleAndActiveTrue(UserRole.SUPER_ADMIN) == 0) {
            throw new IllegalStateException(
                    "Aktif süper admin yok. İlk kurulumda BOOTSTRAP_ADMIN_EMAIL ve BOOTSTRAP_ADMIN_PASSWORD verin.");
        }
    }

    private void createBootstrapAdminIfNeeded() {
        if (bootstrapEmail.isEmpty() && bootstrapPassword.isEmpty()) {
            return;
        }
        if (bootstrapEmail.isEmpty() || bootstrapPassword.length() < minPassword) {
            throw new IllegalStateException(
                    "BOOTSTRAP_ADMIN_EMAIL verilmeli ve BOOTSTRAP_ADMIN_PASSWORD en az " + minPassword + " karakter olmalı");
        }
        if (SeedAccounts.DEFAULT_PASSWORDS.containsKey(bootstrapEmail) || userRepository.existsByEmail(bootstrapEmail)) {
            // Zaten var: tekrar açılışlarda dokunma (şifre ilk kurulumdan sonra panelden değiştirilebilir).
            return;
        }
        User admin = new User();
        admin.setEmail(bootstrapEmail);
        admin.setRole(UserRole.SUPER_ADMIN);
        admin.setPasswordHash(passwordEncoder.encode(bootstrapPassword));
        userRepository.save(admin);
        log.warn("İlk süper admin hesabı oluşturuldu: {}", bootstrapEmail);
    }

    private void disableDefaultPasswordAccounts() {
        SeedAccounts.DEFAULT_PASSWORDS.forEach((email, password) -> userRepository
                .findByEmail(email)
                .filter(User::isActive)
                .filter(u -> passwordEncoder.matches(password, u.getPasswordHash()))
                .ifPresent(u -> {
                    u.setActive(false);
                    userRepository.save(u);
                    log.warn("Varsayılan şifreli hesap devre dışı bırakıldı: {}", email);
                }));
    }
}
