package net.bugleplanet.backend.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.bugleplanet.backend.dto.UpdateProfileRequest;
import net.bugleplanet.backend.dto.UserResponse;
import net.bugleplanet.backend.service.UserService;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.bind.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    // The user always comes from the token, never from the URL or the body
    @PutMapping("/me")
    public UserResponse updateMe(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(Long.valueOf(jwt.getSubject()), request);
    }
}
