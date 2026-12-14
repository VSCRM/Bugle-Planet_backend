package net.bugleplanet.backend.security;

import net.bugleplanet.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// On Render the browser talks HTTPS to the proxy and the proxy talks plain HTTP to the application. Google must be
// given the address the browser used, or the sign-in fails with redirect_uri_mismatch.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ForwardedHeadersTest {
    @Autowired
    private MockMvc mockMvc;

    private String redirectUriFor(MockHttpServletRequestBuilder request)
            throws Exception {
        String location = mockMvc.perform(request).andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getHeader("Location");
        return URLDecoder.decode(location, StandardCharsets.UTF_8);
    }

    @Test
    void theGoogleRedirectAddressFollowsTheProxyHeaders() throws Exception {
        String location = redirectUriFor(get("/oauth2/authorization/google")
                .header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-Host", "api.example.test")
                .header("X-Forwarded-Port", "443"));

        assertThat(location).contains("redirect_uri=https://api.example.test/login/oauth2/code/google");
    }

    @Test
    void withoutProxyHeadersTheAddressIsTheRequestsOwn() throws Exception {
        String location = redirectUriFor(get("/oauth2/authorization/google"));

        assertThat(location).contains("redirect_uri=http://localhost/login/oauth2/code/google");
    }
}
