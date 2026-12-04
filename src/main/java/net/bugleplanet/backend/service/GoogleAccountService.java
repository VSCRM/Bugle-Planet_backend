package net.bugleplanet.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.repository.UserRepository;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Map;

@Log4j2
@Service
@RequiredArgsConstructor
public class GoogleAccountService {
    private final UserRepository users;

    @Transactional
    public User findOrCreate(OAuth2User principal) {
        Map<String, Object> attributes = principal.getAttributes();
        Object sub = attributes.get("sub");
        if (sub == null || String.valueOf(sub).isBlank())
            throw new IllegalStateException("Google profile has no subject id");
        String googleId = String.valueOf(sub);

        User linked = users.findByGoogleId(googleId).orElse(null);
        if (linked != null) {
            log.info("Google login for existing user id={}", linked.getId());
            return linked;
        }

        boolean verified = Boolean.TRUE.equals(attributes.get("email_verified"));
        if (!verified || !(attributes.get("email") instanceof String rawEmail) || rawEmail.isBlank())
            throw new IllegalStateException("Google account has no verified email");
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);

        User existing = users.findByEmailIgnoreCase(email).orElse(null);
        if (existing != null)
            return link(existing, googleId);

        User user = new User();
        user.setEmail(email);
        user.setGoogleId(googleId);
        user.setRole(Role.USER);
        user.setNickname(AuthService.nicknameFor(cleanName(attributes.get("name")), email));
        user.setPasswordHash(null); // Google-only account
        users.saveAndFlush(user);
        log.info("Created new user id={} from Google", user.getId());
        return user;
    }

    private User link(User existing, String googleId) {
        if (existing.getGoogleId() != null)
            throw new IllegalStateException("The account is already linked to another Google account");

        existing.setGoogleId(googleId);
        // Whoever registered this email with a password may not own the mailbox; only Google has proved it.
        // The old password is dropped, the user creates a new one in the profile if needed.
        existing.setPasswordHash(null);
        users.save(existing);
        log.info("Linked Google account to existing user id={} and removed its password", existing.getId());
        return existing;
    }

    // The Google display name becomes the nickname: no markup characters
    private static String cleanName(Object name) {
        return name instanceof String text ? text.replaceAll("[<>]", "").trim() : null;
    }
}
