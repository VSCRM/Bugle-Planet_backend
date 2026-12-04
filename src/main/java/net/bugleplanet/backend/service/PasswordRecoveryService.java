package net.bugleplanet.backend.service;

import jakarta.annotation.PostConstruct;
import lombok.extern.log4j.Log4j2;
import net.bugleplanet.backend.dto.AuthResponse;
import net.bugleplanet.backend.dto.ForgotPasswordResponse;
import net.bugleplanet.backend.dto.ResetPasswordRequest;
import net.bugleplanet.backend.entity.PasswordResetCode;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.error.ApiException;
import net.bugleplanet.backend.error.ErrorCode;
import net.bugleplanet.backend.repository.PasswordResetCodeRepository;
import net.bugleplanet.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Log4j2
@Service
public class PasswordRecoveryService {
    private static final Duration COOLDOWN = Duration.ofSeconds(60);
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final PasswordResetCodeRepository codes;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetMailer mailer;
    private final AuthService authService;
    private final LoginThrottle throttle;
    private final Clock clock;
    private final boolean mailEnabled;
    private final boolean exposeDevCode;

    // Compared against when there is nothing to check, so response time does not reveal which emails exist
    private String dummyHash;

    public PasswordRecoveryService(UserRepository users, PasswordResetCodeRepository codes,
                                   PasswordEncoder passwordEncoder, PasswordResetMailer mailer,
                                   AuthService authService, LoginThrottle throttle, Clock clock,
                                   @Value("${app.mail.enabled:false}") boolean mailEnabled,
                                   @Value("${app.mail.expose-dev-code:false}") boolean exposeDevCode) {
        this.users = users;
        this.codes = codes;
        this.passwordEncoder = passwordEncoder;
        this.mailer = mailer;
        this.authService = authService;
        this.throttle = throttle;
        this.clock = clock;
        this.mailEnabled = mailEnabled;
        this.exposeDevCode = exposeDevCode;
    }

    @PostConstruct
    void initDummyHash() {
        dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    // Always completes the same way, whether or not the email belongs to an account
    @Transactional
    public ForgotPasswordResponse request(String rawEmail) {
        String email = AuthService.normalize(rawEmail);
        String code = issueCode(email);
        return new ForgotPasswordResponse(true, email, mailEnabled, exposeDevCode ? code : null);
    }

    // Returns the plain code, or null when none was issued (unknown or blocked account, cooldown)
    private String issueCode(String email) {
        User found = users.findByEmailIgnoreCase(email).orElse(null);
        // Row lock: two parallel requests cannot create two codes for one user
        User user = found == null ? null : users.findByIdForUpdate(found.getId()).orElse(null);
        if (user == null || !user.isEnabled()) {
            passwordEncoder.matches("000000", dummyHash);
            log.info("Password recovery requested for an unknown or blocked account");
            return null;
        }

        Instant now = Instant.now(clock);
        PasswordResetCode code = codes.findByUserId(user.getId()).orElse(null);
        if (code != null && code.getCreatedAt().plus(COOLDOWN).isAfter(now)) {
            log.info("Password recovery for user id={} skipped: cooldown", user.getId());
            return null;
        }

        String plain = String.format("%06d", RANDOM.nextInt(1_000_000));
        if (code == null) {
            code = new PasswordResetCode();
            code.setUser(user);
        }
        code.setCodeHash(passwordEncoder.encode(plain));
        code.setExpiresAt(now.plus(PasswordResetMailer.CODE_TTL));
        code.setFailedAttempts(0);
        code.setCreatedAt(now);
        codes.save(code);

        mailer.sendCode(user.getEmail(), plain);
        log.info("Password recovery code issued for user id={}", user.getId());
        return plain;
    }

    // noRollbackFor: the failed-attempt counter must be saved although the request ends with an error
    @Transactional(noRollbackFor = ApiException.class)
    public AuthResponse reset(ResetPasswordRequest request) {
        String email = AuthService.normalize(request.email());
        User found = users.findByEmailIgnoreCase(email).orElse(null);
        // Row lock: parallel guesses cannot dodge the attempt counter
        User user = found == null ? null : users.findByIdForUpdate(found.getId()).orElse(null);
        PasswordResetCode code = user == null ? null : codes.findByUserId(user.getId()).orElse(null);

        // The hash comparison always runs, so timing does not tell "no code" from "wrong code"
        boolean matches = passwordEncoder.matches(request.code(), code == null ? dummyHash : code.getCodeHash());
        boolean usable = code != null && code.getFailedAttempts() < MAX_FAILED_ATTEMPTS;

        // Unknown email, no code, wrong code and a used-up code all answer the same
        if (!usable || !matches) {
            if (usable)
                code.setFailedAttempts(code.getFailedAttempts() + 1);
            log.warn("Invalid password recovery code attempt");
            throw new ApiException(ErrorCode.INVALID_CODE, "The code is invalid");
        }
        // Only someone who knows the right code learns that it has expired
        if (!code.getExpiresAt().isAfter(Instant.now(clock))) {
            codes.delete(code);
            throw new ApiException(ErrorCode.CODE_EXPIRED, "The code has expired, request a new one");
        }
        if (!user.isEnabled())
            throw new ApiException(ErrorCode.ACCOUNT_DISABLED, "This account is blocked");

        user.setPasswordHash(passwordEncoder.encode(request.password()));
        codes.delete(code);
        // The owner proved the mailbox, so a sign-in block caused by wrong guesses is lifted
        throttle.reset(email);

        log.info("Password reset for user id={}", user.getId());
        return authService.tokenFor(user);
    }
}
