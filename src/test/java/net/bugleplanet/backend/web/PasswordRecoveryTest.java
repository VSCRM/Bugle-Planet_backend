package net.bugleplanet.backend.web;

import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.LoginAttempt;
import net.bugleplanet.backend.entity.PasswordResetCode;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.repository.LoginAttemptRepository;
import net.bugleplanet.backend.repository.PasswordResetCodeRepository;
import net.bugleplanet.backend.repository.UserRepository;
import net.bugleplanet.backend.service.PasswordResetMailer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import({TestcontainersConfiguration.class, PasswordRecoveryTest.MailConfig.class})
class PasswordRecoveryTest {
    private static final String EMAIL = "olena@example.test";

    // Replaces the logging mailer: the test reads the code the "mailbox" received
    public static class CapturingMailer implements PasswordResetMailer {
        final Map<String, String> lastCode = new ConcurrentHashMap<>();
        volatile int sent;

        @Override
        public void sendCode(String email, String code) {
            lastCode.put(email, code);
            sent++;
        }
    }

    @TestConfiguration
    public static class MailConfig {
        @Bean
        @Primary
        CapturingMailer capturingMailer() {
            return new CapturingMailer();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CapturingMailer mailer;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordResetCodeRepository codes;

    @Autowired
    private LoginAttemptRepository attempts;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void clearMailbox() {
        mailer.lastCode.clear();
        mailer.sent = 0;
    }

    private User saveUser(String passwordOrNull) {
        User user = new User();
        user.setEmail(EMAIL);
        user.setNickname("olena");
        user.setPasswordHash(passwordOrNull == null ? null : passwordEncoder.encode(passwordOrNull));
        return users.saveAndFlush(user);
    }

    private ResultActions forgot(String email) throws Exception {
        return mockMvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\"}"));
    }

    private ResultActions reset(String email, String code, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"code\":\"" + code + "\",\"password\":\"" + password + "\"}"));
    }

    private String requestCode() throws Exception {
        forgot(EMAIL).andExpect(status().isOk());
        return mailer.lastCode.get(EMAIL);
    }

    private String wrong(String code) {
        return code.equals("000000") ? "111111" : "000000";
    }

    @Test
    void sendsASixDigitCodeAndAnswersWithoutRevealingIt() throws Exception {
        saveUser("Passw0rd");

        forgot("Olena@Example.test")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.sent").value(false))
                .andExpect(jsonPath("$.devCode").doesNotExist());

        assertThat(mailer.lastCode.get(EMAIL)).matches("\\d{6}");
    }

    @Test
    void anUnknownEmailGetsTheSameAnswerAndNoMail() throws Exception {
        forgot("nobody@example.test")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.email").value("nobody@example.test"))
                .andExpect(jsonPath("$.sent").value(false));

        assertThat(mailer.sent).isZero();
    }

    @Test
    void aBlockedAccountGetsNoCode() throws Exception {
        User user = saveUser("Passw0rd");
        user.setEnabled(false);
        users.saveAndFlush(user);

        forgot(EMAIL).andExpect(status().isOk());

        assertThat(mailer.sent).isZero();
    }

    @Test
    void theCodeIsStoredHashed() throws Exception {
        User user = saveUser("Passw0rd");
        String code = requestCode();

        PasswordResetCode stored = codes.findByUserId(user.getId()).orElseThrow();
        assertThat(stored.getCodeHash()).isNotEqualTo(code).startsWith("$2");
        assertThat(stored.getExpiresAt()).isAfter(Instant.now().plus(14, ChronoUnit.MINUTES));
    }

    @Test
    void aSecondRequestWithinAMinuteSendsNothing() throws Exception {
        saveUser("Passw0rd");
        String first = requestCode();

        forgot(EMAIL).andExpect(status().isOk());

        assertThat(mailer.sent).isEqualTo(1);
        reset(EMAIL, first, "NewPassw0rd1").andExpect(status().isOk());
    }

    @Test
    void aNewRequestReplacesTheOldCode() throws Exception {
        User user = saveUser("Passw0rd");
        String first = requestCode();
        PasswordResetCode stored = codes.findByUserId(user.getId()).orElseThrow();
        stored.setCreatedAt(Instant.now().minus(2, ChronoUnit.MINUTES));
        codes.saveAndFlush(stored);

        String second = requestCode();

        assertThat(codes.count()).isEqualTo(1);
        if (!first.equals(second))
            reset(EMAIL, first, "NewPassw0rd1").andExpect(status().isBadRequest());
        reset(EMAIL, second, "NewPassw0rd1").andExpect(status().isOk());
    }

    @Test
    void theCodeSetsANewPasswordAndIsSingleUse() throws Exception {
        User user = saveUser("Passw0rd");
        String code = requestCode();

        reset(EMAIL, code, "NewPassw0rd1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.username").value(EMAIL));

        User found = users.findById(user.getId()).orElseThrow();
        assertThat(passwordEncoder.matches("NewPassw0rd1", found.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches("Passw0rd", found.getPasswordHash())).isFalse();
        reset(EMAIL, code, "Another0ne1").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_code"));
    }

    @Test
    void aGoogleOnlyAccountCanSetAPasswordThisWay() throws Exception {
        saveUser(null);
        String code = requestCode();

        reset(EMAIL, code, "NewPassw0rd1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.hasPassword").value(true));
    }

    @Test
    void aWrongCodeIsInvalidAndFiveWrongGuessesKillTheCode() throws Exception {
        saveUser("Passw0rd");
        String code = requestCode();

        for (int i = 0; i < 5; i++)
            reset(EMAIL, wrong(code), "NewPassw0rd1").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("invalid_code"));

        reset(EMAIL, code, "NewPassw0rd1").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_code"));
    }

    @Test
    void anUnknownEmailAndAMissingCodeAnswerLikeAWrongCode() throws Exception {
        saveUser("Passw0rd");

        reset("nobody@example.test", "123456", "NewPassw0rd1").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_code"));
        reset(EMAIL, "123456", "NewPassw0rd1").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_code"));
    }

    @Test
    void anExpiredCodeIsReportedOnlyToSomeoneWhoKnowsIt() throws Exception {
        User user = saveUser("Passw0rd");
        String code = requestCode();
        PasswordResetCode stored = codes.findByUserId(user.getId()).orElseThrow();
        stored.setExpiresAt(Instant.now().minusSeconds(1));
        codes.saveAndFlush(stored);

        reset(EMAIL, wrong(code), "NewPassw0rd1").andExpect(jsonPath("$.code").value("invalid_code"));
        reset(EMAIL, code, "NewPassw0rd1").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("code_expired"));
        assertThat(codes.findByUserId(user.getId())).isEmpty();
    }

    @Test
    void aWeakNewPasswordAndABadCodeFormatListTheirFields() throws Exception {
        saveUser("Passw0rd");
        String code = requestCode();

        reset(EMAIL, code, "weak").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_input"))
                .andExpect(jsonPath("$.fieldErrors.password").exists());
        reset(EMAIL, "12ab", "NewPassw0rd1").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.code").exists());

        // The refused attempts did not use up the code
        reset(EMAIL, code, "NewPassw0rd1").andExpect(status().isOk());
    }

    @Test
    void aResetLiftsASignInBlock() throws Exception {
        saveUser("Passw0rd");
        LoginAttempt attempt = new LoginAttempt();
        attempt.setEmail(EMAIL);
        attempt.setFailedAttempts(5);
        attempt.setBlockedUntil(Instant.now().plus(10, ChronoUnit.MINUTES));
        attempts.saveAndFlush(attempt);
        String code = requestCode();

        reset(EMAIL, code, "NewPassw0rd1").andExpect(status().isOk());

        assertThat(attempts.findById(EMAIL)).isEmpty();
    }
}
