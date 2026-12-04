package net.bugleplanet.backend.security;

import lombok.RequiredArgsConstructor;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.repository.UserRepository;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.List;

// Runs after the signature is verified. The account is loaded on every request, so a deleted or blocked
// account is cut off at once, and the role always comes from the database: a role granted by an
// administrator works with the token the user already has.
@Component
@RequiredArgsConstructor
public class UserJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    private final UserRepository users;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Long id;
        try {
            id = Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException e) {
            throw new BadCredentialsException("The token has no valid subject");
        }

        User user = users.findById(id).orElseThrow(() -> new BadCredentialsException("The account no longer exists"));
        if (!user.isEnabled())
            throw new DisabledException("The account is blocked");

        // The principal stays the Jwt, so controllers can keep using @AuthenticationPrincipal Jwt
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
    }
}
