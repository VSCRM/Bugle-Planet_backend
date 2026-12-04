package net.bugleplanet.backend.web;

import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.repository.UserRepository;
import net.bugleplanet.backend.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class ProfileUpdateTest {
    private static final String PASSWORD = "Passw0rd";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User saveUser(String passwordOrNull) {
        User user = new User();
        user.setEmail("olena@example.test");
        user.setNickname("olena");
        user.setRole(Role.JOURNALIST);
        user.setPasswordHash(passwordOrNull == null ? null : passwordEncoder.encode(passwordOrNull));
        return users.saveAndFlush(user);
    }

    private ResultActions update(User user, String json) throws Exception {
        return mockMvc.perform(put("/api/users/me").header("Authorization", "Bearer " + jwtService.issue(user))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void updatesNicknameAndFullName() throws Exception {
        User user = saveUser(PASSWORD);

        update(user, "{\"nickname\":\"Олена\",\"fullName\":\"Олена Петренко\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("Олена"))
                .andExpect(jsonPath("$.fullName").value("Олена Петренко"))
                .andExpect(jsonPath("$.username").value("olena@example.test"))
                .andExpect(jsonPath("$.hasPassword").value(true));
    }

    @Test
    void anEmptyBodyChangesNothing() throws Exception {
        User user = saveUser(PASSWORD);

        update(user, "{}").andExpect(status().isOk()).andExpect(jsonPath("$.nickname").value("olena"));
    }

    @Test
    void aBlankFullNameClearsItAndMissingFieldsAreLeftOutOfTheJson() throws Exception {
        User user = saveUser(PASSWORD);
        update(user, "{\"fullName\":\"Олена Петренко\"}").andExpect(status().isOk());

        update(user, "{\"fullName\":\"  \"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").doesNotExist())
                .andExpect(jsonPath("$.avatar").doesNotExist());
    }

    @Test
    void aFreshRegistrationHasNoNullFields() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"new@example.test\",\"password\":\"Passw0rd\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.fullName").doesNotExist());
    }

    @Test
    void changesThePasswordWithTheCurrentOne() throws Exception {
        User user = saveUser(PASSWORD);

        update(user, "{\"password\":\"NewPassw0rd\",\"currentPassword\":\"Passw0rd\"}").andExpect(status().isOk());

        assertThat(passwordEncoder.matches("NewPassw0rd", users.findById(user.getId()).orElseThrow()
                .getPasswordHash())).isTrue();
    }

    @Test
    void aWrongCurrentPasswordIsA400AndChangesNothing() throws Exception {
        User user = saveUser(PASSWORD);

        update(user, "{\"nickname\":\"Changed\",\"password\":\"NewPassw0rd\",\"currentPassword\":\"Wrong0ne1\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("wrong_password"));

        User found = users.findById(user.getId()).orElseThrow();
        assertThat(found.getNickname()).isEqualTo("olena");
        assertThat(passwordEncoder.matches(PASSWORD, found.getPasswordHash())).isTrue();
    }

    @Test
    void aMissingCurrentPasswordIsRefused() throws Exception {
        User user = saveUser(PASSWORD);

        update(user, "{\"password\":\"NewPassw0rd\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("wrong_password"));
    }

    @Test
    void aGoogleOnlyAccountCreatesItsFirstPassword() throws Exception {
        User user = saveUser(null);

        update(user, "{\"password\":\"NewPassw0rd\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasPassword").value(true));

        assertThat(users.findById(user.getId()).orElseThrow().getPasswordHash()).isNotNull();
    }

    @Test
    void aWeakNewPasswordListsTheField() throws Exception {
        User user = saveUser(PASSWORD);

        update(user, "{\"password\":\"weak\",\"currentPassword\":\"Passw0rd\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_input"))
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void guessingTheCurrentPasswordIsLimited() throws Exception {
        User user = saveUser(PASSWORD);
        String body = "{\"password\":\"NewPassw0rd\",\"currentPassword\":\"Wrong0ne1\"}";

        for (int i = 0; i < 4; i++)
            update(user, body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("wrong_password"));
        update(user, body).andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("rate_limit"));

        update(user, "{\"password\":\"NewPassw0rd\",\"currentPassword\":\"Passw0rd\"}")
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void aNicknameThatIsTooShortAfterTrimmingIsRefused() throws Exception {
        User user = saveUser(PASSWORD);

        update(user, "{\"nickname\":\"  a\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_input"));
    }

    @Test
    void htmlInTheNicknameIsRefused() throws Exception {
        User user = saveUser(PASSWORD);

        update(user, "{\"nickname\":\"<b>bold</b>\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.nickname").exists());
    }

    @Test
    void emailAndRoleCannotBeChanged() throws Exception {
        User user = saveUser(PASSWORD);

        update(user, "{\"email\":\"other@example.test\",\"role\":\"ADMIN\",\"enabled\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("olena@example.test"))
                .andExpect(jsonPath("$.role").value("JOURNALIST"));

        User found = users.findById(user.getId()).orElseThrow();
        assertThat(found.getRole()).isEqualTo(Role.JOURNALIST);
        assertThat(found.isEnabled()).isTrue();
    }

    @Test
    void requiresSignIn() throws Exception {
        mockMvc.perform(put("/api/users/me").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
