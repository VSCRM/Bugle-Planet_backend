package net.bugleplanet.backend.web;

import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class AuthFlowTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static String body(String email, String password, String nickname) {
        String nick = nickname == null ? "" : ",\"nickname\":\"" + nickname + "\"";
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"" + nick + "}";
    }

    private void register(String email, String password, String nickname) throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body(email, password, nickname))).andExpect(status().isCreated());
    }

    @Test
    void registrationCreatesAUserAndReturnsAToken() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("Olena@Example.test", "Passw0rd", "Olena")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.username").value("olena@example.test"))
                .andExpect(jsonPath("$.user.nickname").value("Olena"))
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andExpect(jsonPath("$.user.hasPassword").value(true))
                .andExpect(content().string(not(containsString("passwordHash"))));

        User saved = users.findByEmailIgnoreCase("olena@example.test").orElseThrow();
        assertThat(saved.getPasswordHash()).isNotEqualTo("Passw0rd").startsWith("$2");
    }

    @Test
    void nicknameDefaultsToThePartBeforeTheAt() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("ivan.melnyk@example.test", "Passw0rd", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.nickname").value("ivan.melnyk"));
    }

    @Test
    void registrationAlwaysCreatesAUserEvenIfTheBodyAsksForAdmin() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"sneaky@example.test\",\"password\":\"Passw0rd\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("USER"));
    }

    @Test
    void duplicateEmailIsRejectedIgnoringCase() throws Exception {
        register("dup@example.test", "Passw0rd", null);

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("DUP@example.test", "Passw0rd", null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("email_taken"));
    }

    @Test
    void weakPasswordAndBadEmailListTheirFields() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("not-an-email", "password", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_input"))
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void loginWithTheRightPasswordReturnsAToken() throws Exception {
        register("login@example.test", "Passw0rd", null);

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body("LOGIN@example.test", "Passw0rd", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.username").value("login@example.test"));
    }

    @Test
    void wrongPasswordAndUnknownEmailLookTheSame() throws Exception {
        register("known@example.test", "Passw0rd", null);

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body("known@example.test", "Wrong0ne1", null)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("invalid_credentials"));
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body("nobody@example.test", "Passw0rd", null)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("invalid_credentials"));
    }

    @Test
    void googleOnlyAccountCannotLogInWithAPassword() throws Exception {
        User user = new User();
        user.setEmail("gonly@example.test");
        user.setNickname("gonly");
        user.setGoogleId("g-1");
        users.saveAndFlush(user);

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body("gonly@example.test", "Passw0rd", null)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("invalid_credentials"));
    }

    @Test
    void meReturnsTheUserOfTheToken() throws Exception {
        String token = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("me@example.test", "Passw0rd", "Me")))
                .andReturn().getResponse().getContentAsString()
                .replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("me@example.test"))
                .andExpect(jsonPath("$.nickname").value("Me"))
                .andExpect(jsonPath("$.hasPassword").value(true));
    }

    @Test
    void protectedEndpointsAnswerWithAJsonProblem() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("unauthorized"));
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer not-a-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("unauthorized"));
    }

    @Test
    void tokenOfADeletedAccountIsRejected() throws Exception {
        String token = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("gone@example.test", "Passw0rd", null)))
                .andReturn().getResponse().getContentAsString()
                .replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");
        users.delete(users.findByEmailIgnoreCase("gone@example.test").orElseThrow());
        users.flush();

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("unauthorized"));
    }

    @Test
    void corsPreflightAllowsAcceptLanguage() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options("/api/auth/login")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type,accept-language"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }
}
