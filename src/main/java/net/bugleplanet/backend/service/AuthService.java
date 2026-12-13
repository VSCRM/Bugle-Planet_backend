package net.bugleplanet.backend.service;

import lombok.RequiredArgsConstructor;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.bugleplanet.backend.dto.AuthResponse;
import net.bugleplanet.backend.dto.LoginRequest;
import net.bugleplanet.backend.dto.RegisterRequest;
import net.bugleplanet.backend.dto.UserResponse;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.error.ApiException;
import net.bugleplanet.backend.error.ErrorCode;
import net.bugleplanet.backend.repository.UserRepository;
import net.bugleplanet.backend.security.JwtService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Log4j2
@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    // Compared against when the email is unknown, so the response time does not reveal which emails exist
    private String dummyHash;
    private final LoginThrottle throttle;
    private final ImageUrls imageUrls;

    @PostConstruct
    void initDummyHash() {
        dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        if (users.existsByEmailIgnoreCase(email))
            throw emailTaken();

        User user = new User();
        user.setEmail(email);
        user.setNickname(nicknameFor(request.nickname(), email));
        user.setRole(Role.USER);
        user.setPasswordHash(passwordEncoder.encode(request.password()));

        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Two parallel registrations of the same email: the unique index decides
            throw emailTaken();
        }
        log.info("Registered new user id={}", user.getId());
        return tokenFor(user);
    }

    // noRollbackFor: the failed-attempt counter must be saved although the request ends with an error
    @Transactional(noRollbackFor = ApiException.class)
    public AuthResponse login(LoginRequest request) {
        String email =normalize(request.email());
        throttle.assertNotBlocked(email);

        User user = users.findByEmailIgnoreCase(email).orElse(null);
        String hash = (user != null && user.getPasswordHash() != null) ? user.getPasswordHash() : dummyHash;

        boolean matches = passwordEncoder.matches(request.password(), hash);
        if (user == null || user.getPasswordHash() == null || !matches) {
            log.warn("Failed login attempt");
            // Throws RATE_LIMIT instead when this failure is the one that blocks the email
            throttle.recordFailure(email);
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "Incorrect email or password");
        }

        throttle.reset(email);
        // Only someone who knows the password learns that the account is blocked
        if (!user.isEnabled()) {
            log.warn("Blocked user id={} tried to log in", user.getId());
            throw new ApiException(ErrorCode.ACCOUNT_DISABLED, "This account is blocked");
        }

        log.info("User id={} logged in", user.getId());
        return tokenFor(user);
    }

    @Transactional(readOnly = true)
    public UserResponse currentUser(Long userId) {
        // The user is loaded again on every call, so the token of a deleted account stops working at once
        return users.findById(userId).map(user -> UserResponse.from(user, imageUrls))
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED, "The account no longer exists"));
    }

    AuthResponse tokenFor(User user) {
        return AuthResponse.of(jwtService.issue(user), UserResponse.from(user, imageUrls));
    }

    static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    static String nicknameFor(String requested, String email) {
        String nickname = (requested != null && !requested.isBlank()) ? requested.trim() : email.substring(0, email.indexOf('@'));
        if (nickname.length() > 32)
            nickname = nickname.substring(0, 32);
        return nickname.length() < 2 ? nickname + "_" : nickname;
    }

    private static ApiException emailTaken() {
        return new ApiException(ErrorCode.EMAIL_TAKEN, "This email is already registered");
    }
}
