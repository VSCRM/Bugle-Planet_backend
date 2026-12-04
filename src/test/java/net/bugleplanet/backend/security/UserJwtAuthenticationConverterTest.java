package net.bugleplanet.backend.security;

import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
@Import(TestcontainersConfiguration.class)
class UserJwtAuthenticationConverterTest {
    @Autowired
    private UserRepository users;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private UserJwtAuthenticationConverter converter;

    private User saveUser() {
        User user = new User();
        user.setEmail("olena@example.test");
        user.setNickname("olena");
        return users.saveAndFlush(user);
    }

    private Jwt tokenOf(User user) {
        return jwtDecoder.decode(jwtService.issue(user));
    }

    @Test
    void theRoleComesFromTheDatabaseNotFromTheToken() {
        User user = saveUser();
        Jwt jwt = tokenOf(user);
        assertThat(converter.convert(jwt).getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_USER");

        user.setRole(Role.JOURNALIST);
        users.saveAndFlush(user);

        assertThat(converter.convert(jwt).getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_JOURNALIST");
    }

    @Test
    void thePrincipalIsTheJwt() {
        Jwt jwt = tokenOf(saveUser());

        assertThat(converter.convert(jwt).getPrincipal()).isSameAs(jwt);
    }

    @Test
    void aBlockedAccountIsRejected() {
        User user = saveUser();
        Jwt jwt = tokenOf(user);
        user.setEnabled(false);
        users.saveAndFlush(user);

        assertThatThrownBy(() -> converter.convert(jwt)).isInstanceOf(DisabledException.class);
    }

    @Test
    void aDeletedAccountIsRejected() {
        User user = saveUser();
        Jwt jwt = tokenOf(user);
        users.delete(user);
        users.flush();

        assertThatThrownBy(() -> converter.convert(jwt)).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void aTokenWithoutANumericSubjectIsRejected() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS256").subject("abc").build();

        assertThatThrownBy(() -> converter.convert(jwt)).isInstanceOf(BadCredentialsException.class);
    }
}
