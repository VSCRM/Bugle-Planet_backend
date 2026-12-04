package net.bugleplanet.backend.security;

import net.bugleplanet.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class GoogleOAuthFlowTest {
    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Value("${spring.security.oauth2.client.registration.google.client-id}")
    private String clientId;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theAuthorizationEndpointRedirectsToGoogleWithStateAndClientId() throws Exception {
        String location = mockMvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getHeader("Location");

        assertThat(location).startsWith("https://accounts.google.com/o/oauth2/v2/auth")
                .contains("client_id=" + clientId)
                .contains("state=")
                .contains("nonce=")
                .contains("redirect_uri=");
    }

    @Test
    void aCallbackWithoutAMatchingStateGoesToTheFrontendErrorPage() throws Exception {
        mockMvc.perform(get("/login/oauth2/code/google").param("code", "fake").param("state", "forged"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(frontendUrl.replaceAll("/+$", "") + "/login?error=google"));
    }

    @Test
    void theApiStaysProtectedByBearerTokenOnly() throws Exception {
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }
}
