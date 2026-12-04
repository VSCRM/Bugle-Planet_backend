package net.bugleplanet.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.bugleplanet.backend.entity.LoginAttempt;
import net.bugleplanet.backend.error.ApiException;
import net.bugleplanet.backend.error.ErrorCode;
import net.bugleplanet.backend.repository.LoginAttemptRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

// 5 failures for one key block it for 15 minutes. The key is an email for sign-in (unknown emails are counted
// too, so the answer never reveals which accounts exist) or "pwchange:<userId>" for guesses of the current
// password in the profile.
@Log4j2
@Service
@RequiredArgsConstructor
public class LoginThrottle {
    static final int MAX_FAILED_ATTEMPTS = 5;
    static final Duration BLOCK_DURATION = Duration.ofMinutes(15);
    private final LoginAttemptRepository attempts;
    private final Clock clock;

    // Throws RATE_LIMIT while the key is blocked
    @Transactional
    public void assertNotBlocked(String key) {
        Instant now = Instant.now(clock);
        attempts.findById(key).filter(attempt -> isBlocked(attempt, now)).ifPresent(attempt -> {
            throw rateLimit(attempt, now);
        });
    }

    // Counts a failure; throws RATE_LIMIT when this very failure blocks the key
    @Transactional
    public void recordFailure(String key) {
        attempts.insertIfAbsent(key);
        LoginAttempt attempt = attempts.findByEmailForUpdate(key).orElseThrow();
        Instant now = Instant.now(clock);

        // An expired block starts a fresh count
        if (attempt.getBlockedUntil() != null && !attempt.getBlockedUntil().isAfter(now)) {
            attempt.setFailedAttempts(0);
            attempt.setBlockedUntil(null);
        }
        attempt.setFailedAttempts(attempt.getFailedAttempts() + 1);
        attempt.setUpdatedAt(now);
        if (attempt.getFailedAttempts() >= MAX_FAILED_ATTEMPTS) {
            attempt.setBlockedUntil(now.plus(BLOCK_DURATION));
            log.warn("Blocked for {} minutes after {} failed attempts", BLOCK_DURATION.toMinutes(),
                    attempt.getFailedAttempts());
        }
        attempts.saveAndFlush(attempt);

        if (isBlocked(attempt, now))
            throw rateLimit(attempt, now);
    }

    // A correct password clears the counter
    @Transactional
    public void reset(String key) {
        attempts.findById(key).ifPresent(attempts::delete);
    }

    private static boolean isBlocked(LoginAttempt attempt, Instant now) {
        return attempt.getBlockedUntil() != null && attempt.getBlockedUntil().isAfter(now);
    }

    private static ApiException rateLimit(LoginAttempt attempt, Instant now) {
        long seconds = Duration.between(now, attempt.getBlockedUntil()).toSeconds();
        int minutes = (int) Math.max(1, (seconds + 59) / 60);
        return new ApiException(ErrorCode.RATE_LIMIT, "Too many failed attempts, try again later", minutes);
    }
}
