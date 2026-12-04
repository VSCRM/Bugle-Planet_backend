package net.bugleplanet.backend.config;

import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
@Import(TestcontainersConfiguration.class)
class AdminBootstrapTest {
    private static final String PASSWORD = "Str0ngAdminPass";

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private AdminBootstrap bootstrap(String email, String password) {
        return new AdminBootstrap(users, passwordEncoder, email, password);
    }

    @Test
    void createsTheAdministratorWhenConfigured() {
        bootstrap(" Boss@Example.test ", PASSWORD).run(null);

        User admin = users.findByEmailIgnoreCase("boss@example.test").orElseThrow();
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.isEnabled()).isTrue();
        assertThat(admin.getNickname()).isEqualTo("admin");
        assertThat(passwordEncoder.matches(PASSWORD, admin.getPasswordHash())).isTrue();
    }

    @Test
    void doesNothingWhenNotConfigured() {
        long before = users.count();

        bootstrap("", "").run(null);

        assertThat(users.count()).isEqualTo(before);
    }

    @Test
    void doesNothingWhenOnlyHalfIsConfigured() {
        long before = users.count();

        bootstrap("boss@example.test", "").run(null);
        bootstrap("", PASSWORD).run(null);

        assertThat(users.count()).isEqualTo(before);
    }

    @Test
    void runningTwiceCreatesOneAdministrator() {
        bootstrap("boss@example.test", PASSWORD).run(null);
        bootstrap("boss@example.test", PASSWORD).run(null);

        assertThat(users.findAll().stream().filter(u -> u.getEmail().equals("boss@example.test"))).hasSize(1);
    }

    @Test
    void doesNotChangeAnExistingAccount() {
        User reader = new User();
        reader.setEmail("boss@example.test");
        reader.setNickname("reader");
        reader.setPasswordHash(passwordEncoder.encode("Original1Pass"));
        users.saveAndFlush(reader);

        bootstrap("boss@example.test", PASSWORD).run(null);

        User found = users.findByEmailIgnoreCase("boss@example.test").orElseThrow();
        assertThat(found.getRole()).isEqualTo(Role.USER);
        assertThat(passwordEncoder.matches("Original1Pass", found.getPasswordHash())).isTrue();
    }

    @Test
    void refusesAShortPassword() {
        assertThatThrownBy(() -> bootstrap("boss@example.test", "Short1Aa").run(null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void refusesAPasswordThatBreaksTheRules() {
        assertThatThrownBy(() -> bootstrap("boss@example.test", "alllowercase123").run(null))
                .isInstanceOf(IllegalStateException.class);
    }
}
