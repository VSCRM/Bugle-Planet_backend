package net.bugleplanet.backend.service;

import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
@Import(TestcontainersConfiguration.class)
class GoogleAccountServiceTest {
    @Autowired
    private GoogleAccountService service;

    @Autowired
    private UserRepository users;

    private OAuth2User google(String sub, String email, boolean verified, String name) {
        Map<String, Object> attributes = new HashMap<>();
        if (sub != null)
            attributes.put("sub", sub);
        attributes.put("email", email);
        attributes.put("email_verified", verified);
        if (name != null)
            attributes.put("name", name);
        return new DefaultOAuth2User(List.of(new SimpleGrantedAuthority("ROLE_USER")), attributes,
                sub != null ? "sub" : "email");
    }

    private OAuth2User google(String sub, String email, boolean verified) {
        return google(sub, email, verified, "Іван Іваненко");
    }

    private User saveUser(String email, Role role, String passwordHash) {
        User user = new User();
        user.setEmail(email);
        user.setNickname("nick");
        user.setRole(role);
        user.setPasswordHash(passwordHash);
        return users.saveAndFlush(user);
    }

    @Test
    void createsAUserWithoutAPasswordForANewGoogleUser() {
        User user = service.findOrCreate(google("1001", "New.User@Gmail.com", true));

        assertThat(user.getId()).isNotNull();
        assertThat(user.getEmail()).isEqualTo("new.user@gmail.com");
        assertThat(user.getGoogleId()).isEqualTo("1001");
        assertThat(user.getRole()).isEqualTo(Role.USER);
        assertThat(user.getNickname()).isEqualTo("Іван Іваненко");
        assertThat(user.getPasswordHash()).isNull();
    }

    @Test
    void theNicknameFallsBackToTheEmailWhenThereIsNoName() {
        assertThat(service.findOrCreate(google("1", "ivan.melnyk@gmail.com", true, null)).getNickname())
                .isEqualTo("ivan.melnyk");
        assertThat(service.findOrCreate(google("2", "olena@gmail.com", true, "  ")).getNickname())
                .isEqualTo("olena");
    }

    @Test
    void markupCharactersAreRemovedFromTheName() {
        User user = service.findOrCreate(google("3", "x@gmail.com", true, "<script>alert(1)</script>"));

        assertThat(user.getNickname()).doesNotContain("<").doesNotContain(">");
    }

    @Test
    void aLongNameIsCutToTheNicknameLimit() {
        User user = service.findOrCreate(google("4", "long@gmail.com", true, "A".repeat(80)));

        assertThat(user.getNickname()).hasSize(32);
    }

    @Test
    void aSecondLoginReturnsTheSameUser() {
        User first = service.findOrCreate(google("1001", "a@gmail.com", true));
        User second = service.findOrCreate(google("1001", "changed@gmail.com", true));

        assertThat(second.getId()).isEqualTo(first.getId());
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void linksAnExistingAccountByVerifiedEmailAndKeepsItsRole() {
        User existing = saveUser("olena@gmail.com", Role.JOURNALIST, null);

        User linked = service.findOrCreate(google("2002", "OLENA@gmail.com", true));

        assertThat(linked.getId()).isEqualTo(existing.getId());
        assertThat(linked.getGoogleId()).isEqualTo("2002");
        assertThat(linked.getRole()).isEqualTo(Role.JOURNALIST);
        assertThat(linked.getNickname()).isEqualTo("nick");
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void linkingRemovesAPasswordSetBeforeGoogleProvedTheMailbox() {
        saveUser("victim@gmail.com", Role.USER, "$2a$10$planted-by-someone-else");

        User linked = service.findOrCreate(google("2003", "victim@gmail.com", true));

        assertThat(linked.getPasswordHash()).isNull();
    }

    @Test
    void aLaterLoginKeepsAPasswordTheUserCreatedAfterwards() {
        User linked = service.findOrCreate(google("2004", "keep@gmail.com", true));
        linked.setPasswordHash("$2a$10$created-by-the-owner");
        users.saveAndFlush(linked);

        User again = service.findOrCreate(google("2004", "keep@gmail.com", true));

        assertThat(again.getPasswordHash()).isEqualTo("$2a$10$created-by-the-owner");
    }

    @Test
    void refusesAnUnverifiedEmailSoAccountsCannotBeTakenOver() {
        saveUser("victim@gmail.com", Role.USER, "$2a$10$hash");

        assertThatThrownBy(() -> service.findOrCreate(google("3003", "victim@gmail.com", false)))
                .isInstanceOf(IllegalStateException.class);

        User victim = users.findByEmailIgnoreCase("victim@gmail.com").orElseThrow();
        assertThat(victim.getGoogleId()).isNull();
        assertThat(victim.getPasswordHash()).isEqualTo("$2a$10$hash");
    }

    @Test
    void refusesAnEmailLinkedToAnotherGoogleAccount() {
        service.findOrCreate(google("4001", "shared@gmail.com", true));

        assertThatThrownBy(() -> service.findOrCreate(google("4002", "shared@gmail.com", true)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(users.findByEmailIgnoreCase("shared@gmail.com").orElseThrow().getGoogleId()).isEqualTo("4001");
    }

    @Test
    void refusesAProfileWithoutASubject() {
        assertThatThrownBy(() -> service.findOrCreate(google(null, "nosub@gmail.com", true)))
                .isInstanceOf(IllegalStateException.class);
    }
}
