package net.bugleplanet.backend.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.bugleplanet.backend.dto.AuthResponse;
import net.bugleplanet.backend.dto.LoginRequest;
import net.bugleplanet.backend.dto.RegisterRequest;
import net.bugleplanet.backend.dto.UserResponse;
import net.bugleplanet.backend.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.bind.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Auth", description = "Registration, sign-in, password recovery")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;

    @SecurityRequirements
    @Operation(summary = "Register a reader", description = "Returns a token: the new user is signed in at once.")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @SecurityRequirements
    @Operation(summary = "Sign in with email and password",
            description = "Five wrong passwords in a row lock the account for a while (429 rate_limit).")
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @Operation(summary = "The signed-in user", description = "Also the way to check that a stored token still works.")
    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return authService.currentUser(Long.valueOf(jwt.getSubject()));
    }
}
