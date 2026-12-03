package net.bugleplanet.backend.repository;

import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
@Import(TestcontainersConfiguration.class)
class UserRepositoryTest {
    @Autowired
    private UserRepository users;

    @Autowired
    private JdbcTemplate jdbc;

    private User newUser(String email) {
        User user = new User();
        user.setEmail(email);
        user.setNickname("nick");
        user.setPasswordHash("$2a$10$hash");
        return user;
    }

    @Test
    void savesUserWithDefaults() {
        User saved = users.saveAndFlush(newUser("reader@example.test"));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getRole()).isEqualTo(Role.USER);
        assertThat(saved.isEnabled()).isTrue();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getFullName()).isNull();
    }

    @Test
    void findsByEmailIgnoringCase() {
        users.saveAndFlush(newUser("Reader@Example.test"));

        assertThat(users.findByEmailIgnoreCase("reader@example.test")).isPresent();
        assertThat(users.existsByEmailIgnoreCase("READER@EXAMPLE.TEST")).isTrue();
        assertThat(users.existsByEmailIgnoreCase("other@example.test")).isFalse();
    }

    @Test
    void rejectsDuplicateEmailRegardlessOfCase() {
        users.saveAndFlush(newUser("dup@example.test"));

        assertThatThrownBy(() -> users.saveAndFlush(newUser("DUP@example.test")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void googleOnlyAccountHasNoPassword() {
        User user = newUser("google@example.test");
        user.setPasswordHash(null);
        user.setGoogleId("1234567890");
        users.saveAndFlush(user);

        User found = users.findByGoogleId("1234567890").orElseThrow();
        assertThat(found.getPasswordHash()).isNull();
        assertThat(users.findByGoogleId("missing")).isEmpty();
    }

    @Test
    void rejectsTheSameGoogleIdTwice() {
        User first = newUser("g1@example.test");
        first.setGoogleId("same");
        users.saveAndFlush(first);
        User second = newUser("g2@example.test");
        second.setGoogleId("same");

        assertThatThrownBy(() -> users.saveAndFlush(second)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void countsOnlyEnabledAdmins() {
        User active = newUser("admin1@example.test");
        active.setRole(Role.ADMIN);
        User blocked = newUser("admin2@example.test");
        blocked.setRole(Role.ADMIN);
        blocked.setEnabled(false);
        users.save(active);
        users.save(blocked);
        users.save(newUser("reader@example.test"));
        users.flush();

        assertThat(users.countByRoleAndEnabledTrue(Role.ADMIN)).isEqualTo(1);
    }

    @Test
    void lockedLookupFindsTheUser() {
        User saved = users.saveAndFlush(newUser("lock@example.test"));

        assertThat(users.findByIdForUpdate(saved.getId())).isPresent();
        assertThat(users.findByIdForUpdate(-1L)).isEmpty();
    }

    @Test
    void databaseRejectsAnUnknownRole() {
        assertThatThrownBy(() -> jdbc.update("INSERT INTO users (email, nickname, role) VALUES (?, ?, ?)",
                "hacker@example.test", "hacker", "SUPERUSER")).isInstanceOf(DataIntegrityViolationException.class);
    }
}
