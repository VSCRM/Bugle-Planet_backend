package net.bugleplanet.backend.web;

import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.LoginAttempt;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.repository.LoginAttemptRepository;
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

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class LoginProtectionTest {
    private static final String PASSWORD = "Passw0rd";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private LoginAttemptRepository attempts;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User saveUser(String email, boolean enabled) {
        User user = new User();
        user.setEmail(email);
        user.setNickname("nick");
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        user.setEnabled(enabled);
        return users.saveAndFlush(user);
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }

    private void failTimes(String email, int times) throws Exception {
        for (int i = 0; i < times; i++)
            login(email, "Wrong0ne1").andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("invalid_credentials"));
    }

    @Test
    void fifthWrongPasswordBlocksTheEmail() throws Exception {
        saveUser("block@example.test", true);

        failTimes("block@example.test", 4);

        login("block@example.test", "Wrong0ne1")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "900"))
                .andExpect(jsonPath("$.code").value("rate_limit"))
                .andExpect(jsonPath("$.retryAfterMinutes").value(15));
    }

    @Test
    void blockedEmailIsRejectedEvenWithTheRightPassword() throws Exception {
        saveUser("locked@example.test", true);
        failTimes("locked@example.test", 4);
        login("locked@example.test", "Wrong0ne1").andExpect(status().isTooManyRequests());

        login("locked@example.test", PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("rate_limit"));
    }

    @Test
    void aSuccessfulLoginResetsTheCounter() throws Exception {
        saveUser("reset@example.test", true);

        failTimes("reset@example.test", 4);
        login("reset@example.test", PASSWORD).andExpect(status().isOk());
        failTimes("reset@example.test", 4);
    }

    @Test
    void unknownEmailsAreCountedToo() throws Exception {
        failTimes("nobody@example.test", 4);

        login("nobody@example.test", "Wrong0ne1").andExpect(status().isTooManyRequests());
    }

    @Test
    void anExpiredBlockIsLifted() throws Exception {
        saveUser("expired@example.test", true);
        LoginAttempt attempt = new LoginAttempt();
        attempt.setEmail("expired@example.test");
        attempt.setFailedAttempts(5);
        attempt.setBlockedUntil(Instant.now().minus(1, ChronoUnit.MINUTES));
        attempts.saveAndFlush(attempt);

        login("expired@example.test", PASSWORD).andExpect(status().isOk());

        assertThat(attempts.findById("expired@example.test")).isEmpty();
    }

    @Test
    void blockedAccountCannotLogIn() throws Exception {
        saveUser("banned@example.test", false);

        login("banned@example.test", PASSWORD)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("account_disabled"));
    }

    @Test
    void wrongPasswordDoesNotRevealThatTheAccountIsBlocked() throws Exception {
        saveUser("hidden@example.test", false);

        login("hidden@example.test", "Wrong0ne1")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("invalid_credentials"));
    }

    @Test
    void tokenOfABlockedAccountStopsWorking() throws Exception {
        User user = saveUser("later@example.test", true);
        String token = jwtService.issue(user);
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token)).andExpect(status().isOk());

        user.setEnabled(false);
        users.saveAndFlush(user);

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("account_disabled"));
    }
}
