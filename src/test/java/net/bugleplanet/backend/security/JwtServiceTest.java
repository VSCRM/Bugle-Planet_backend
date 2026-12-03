package net.bugleplanet.backend.security;

import net.bugleplanet.backend.config.JwtConfig;
import net.bugleplanet.backend.config.JwtProperties;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {
    private static final String SECRET = "unit-test-secret-unit-test-secret-0123456789";
    private static final String OTHER_SECRET = "another-secret-another-secret-0123456789ab";

    private final JwtConfig config = new JwtConfig();

    private JwtProperties props(String secret, Duration ttl) {
        return new JwtProperties(secret, ttl, "bugle-planet");
    }

    private JwtService service(JwtProperties props) {
        return service(props, Clock.systemUTC());
    }

    private JwtService service(JwtProperties props, Clock clock) {
        return new JwtService(config.jwtEncoder(config.jwtSecretKey(props)), props, clock);
    }

    private JwtDecoder decoder(JwtProperties props) {
        return config.jwtDecoder(config.jwtSecretKey(props), props);
    }

    private User user() {
        User user = new User();
        user.setId(7L);
        user.setEmail("olena@example.test");
        user.setNickname("olena");
        user.setRole(Role.JOURNALIST);
        return user;
    }

    @Test
    void issuedTokenCarriesExpectedClaims() {
        JwtProperties props = props(SECRET, Duration.ofHours(1));

        String token = service(props).issue(user());
        Jwt jwt = decoder(props).decode(token);

        assertThat(jwt.getSubject()).isEqualTo("7");
        assertThat(jwt.getClaimAsString("email")).isEqualTo("olena@example.test");
        assertThat(jwt.getClaimAsString("role")).isEqualTo("JOURNALIST");
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("bugle-planet");
        assertThat(jwt.getExpiresAt()).isAfter(jwt.getIssuedAt());
    }

    @Test
    void rejectsExpiredToken() {
        JwtProperties props = props(SECRET, Duration.ofMinutes(5));
        Clock pastClock = Clock.fixed(Instant.now().minus(Duration.ofMinutes(10)), ZoneOffset.UTC);

        String token = service(props, pastClock).issue(user());

        assertThatThrownBy(() -> decoder(props).decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsTokenSignedWithAnotherKey() {
        String token = service(props(OTHER_SECRET, Duration.ofHours(1))).issue(user());

        assertThatThrownBy(() -> decoder(props(SECRET, Duration.ofHours(1))).decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsTokenFromAnotherIssuer() {
        JwtProperties foreign = new JwtProperties(SECRET, Duration.ofHours(1), "someone-else");
        String token = service(foreign).issue(user());

        assertThatThrownBy(() -> decoder(props(SECRET, Duration.ofHours(1))).decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsTamperedToken() {
        JwtProperties props = props(SECRET, Duration.ofHours(1));
        String token = service(props).issue(user());
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertThatThrownBy(() -> decoder(props).decode(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsTooShortSecret() {
        assertThatThrownBy(() -> config.jwtSecretKey(props("short", Duration.ofHours(1))))
                .isInstanceOf(IllegalStateException.class);
    }
}
