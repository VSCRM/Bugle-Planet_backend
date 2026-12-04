package net.bugleplanet.backend.config;

import lombok.extern.log4j.Log4j2;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.repository.UserRepository;
import net.bugleplanet.backend.security.PasswordRules;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

// Creates the first ADMIN from BOOTSTRAP_ADMIN_EMAIL / BOOTSTRAP_ADMIN_PASSWORD when both are set.
// Nobody can become an administrator through the API: registration always creates a USER.
@Log4j2
@Component
public class AdminBootstrap implements ApplicationRunner {
    private static final int MIN_PASSWORD_LENGTH = 10;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public AdminBootstrap(UserRepository users, PasswordEncoder passwordEncoder,
                          @Value("${app.bootstrap.admin.email:}") String email,
                          @Value("${app.bootstrap.admin.password:}") String password) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() && password.isBlank())
            return;
        if (email.isBlank() || password.isBlank()) {
            log.warn("BOOTSTRAP_ADMIN_EMAIL and BOOTSTRAP_ADMIN_PASSWORD must both be set, no administrator created");
            return;
        }
        if (password.length() < MIN_PASSWORD_LENGTH || !PasswordRules.isValid(password))
            throw new IllegalStateException("BOOTSTRAP_ADMIN_PASSWORD must be at least " + MIN_PASSWORD_LENGTH
                    + " characters and follow the password rules: " + PasswordRules.MESSAGE);

        String normalized = email.trim().toLowerCase(Locale.ROOT);
        User existing = users.findByEmailIgnoreCase(normalized).orElse(null);
        if (existing != null) {
            if (existing.getRole() == Role.ADMIN)
                log.info("Bootstrap admin already exists, nothing to do");
            else
                log.warn("Account {} exists but is not an administrator; it is not changed", existing.getId());
            return;
        }

        User admin = new User();
        admin.setEmail(normalized);
        admin.setNickname("admin");
        admin.setRole(Role.ADMIN);
        admin.setPasswordHash(passwordEncoder.encode(password));
        try {
            users.saveAndFlush(admin);
            log.info("Bootstrap admin created id={}", admin.getId());
        } catch (DataIntegrityViolationException e) {
            // Another instance created it a moment earlier
            log.info("Bootstrap admin was created by another instance");
        }
    }
}
