package net.bugleplanet.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.bugleplanet.backend.dto.UpdateProfileRequest;
import net.bugleplanet.backend.dto.UserResponse;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.error.ApiException;
import net.bugleplanet.backend.error.ErrorCode;
import net.bugleplanet.backend.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Log4j2
@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final LoginThrottle throttle;

    // noRollbackFor: a wrong current password must still be counted. That is why every check runs BEFORE the
    // first change: nothing is half-updated when an ApiException is thrown.
    @Transactional(noRollbackFor = ApiException.class)
    public UserResponse updateProfile(Long userId, UpdateProfileRequest request) {
        User user = users.findByIdForUpdate(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED, "The account no longer exists"));

        String nickname = request.nickname() == null ? null : request.nickname().trim();
        if (nickname != null && nickname.length() < 2)
            throw new ApiException(ErrorCode.INVALID_INPUT, "Nickname must be 2-32 characters");
        if (request.password() != null)
            checkCurrentPassword(user, request.currentPassword());

        if (nickname != null)
            user.setNickname(nickname);
        if (request.fullName() != null)
            user.setFullName(request.fullName().isBlank() ? null : request.fullName().trim());
        if (request.password() != null)
            user.setPasswordHash(passwordEncoder.encode(request.password()));

        log.info("User id={} updated the profile", user.getId());
        return UserResponse.from(user);
    }

    private void checkCurrentPassword(User user, String currentPassword) {
        // A Google-only account has no password yet: it creates the first one without proving an old one
        if (user.getPasswordHash() == null)
            return;

        String key = "pwchange:" + user.getId();
        throttle.assertNotBlocked(key);
        if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            // Throws RATE_LIMIT instead when this failure blocks further guesses
            throttle.recordFailure(key);
            throw new ApiException(ErrorCode.WRONG_PASSWORD, "The current password is incorrect");
        }
        throttle.reset(key);
    }
}
