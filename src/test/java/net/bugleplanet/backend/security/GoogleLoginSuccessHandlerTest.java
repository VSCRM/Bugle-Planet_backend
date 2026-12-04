package net.bugleplanet.backend.security;

import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
@Import(TestcontainersConfiguration.class)
class GoogleLoginSuccessHandlerTest {
    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Autowired
    private GoogleLoginSuccessHandler handler;

    @Autowired
    private JwtDecoder decoder;

    @Autowired
    private UserRepository users;

    private String base() {
        return frontendUrl.replaceAll("/+$", "");
    }

    private OAuth2AuthenticationToken token(Map<String, Object> attributes) {
        var principal = new DefaultOAuth2User(List.of(new SimpleGrantedAuthority("ROLE_USER")), attributes, "sub");
        return new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google");
    }

    @Test
    void redirectsToTheFrontendWithAValidTokenInTheFragment() throws Exception {
        var response = new MockHttpServletResponse();
        String prefix = base() + "/oauth-callback#token=";

        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response,
                token(Map.of("sub", "555", "email", "g.user@gmail.com", "email_verified", true, "name", "Google User")));

        String location = response.getRedirectedUrl();
        assertThat(location).startsWith(prefix);
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");

        Jwt jwt = decoder.decode(location.substring(prefix.length()));
        assertThat(jwt.getClaimAsString("role")).isEqualTo("USER");
        assertThat(jwt.getClaimAsString("email")).isEqualTo("g.user@gmail.com");
    }

    @Test
    void anUnverifiedEmailGoesToTheErrorPageWithoutAToken() throws Exception {
        var response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response,
                token(Map.of("sub", "556", "email", "x@gmail.com", "email_verified", false)));

        assertThat(response.getRedirectedUrl()).isEqualTo(base() + "/login?error=google");
    }

    @Test
    void aBlockedAccountGetsNoToken() throws Exception {
        User blocked = new User();
        blocked.setEmail("blocked@gmail.com");
        blocked.setNickname("blocked");
        blocked.setGoogleId("777");
        blocked.setEnabled(false);
        users.saveAndFlush(blocked);
        var response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response,
                token(Map.of("sub", "777", "email", "blocked@gmail.com", "email_verified", true)));

        assertThat(response.getRedirectedUrl()).isEqualTo(base() + "/login?error=google");
    }
}
