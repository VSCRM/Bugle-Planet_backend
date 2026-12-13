package net.bugleplanet.backend.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.bugleplanet.backend.dto.AuthResponse;
import net.bugleplanet.backend.dto.ForgotPasswordRequest;
import net.bugleplanet.backend.dto.ForgotPasswordResponse;
import net.bugleplanet.backend.dto.ResetPasswordRequest;
import net.bugleplanet.backend.service.PasswordRecoveryService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Auth", description = "Registration, sign-in, password recovery")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class PasswordRecoveryController {
    private final PasswordRecoveryService recovery;

    @SecurityRequirements
    @Operation(summary = "Send a recovery code by email",
            description = "The answer is the same whether or not the email is registered.")
    @PostMapping("/forgot-password")
    public ForgotPasswordResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return recovery.request(request.email());
    }

    @SecurityRequirements
    @Operation(summary = "Set a new password with the code",
            description = "Returns a token: the user is signed in at once.")
    @PostMapping("/reset-password")
    public AuthResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return recovery.reset(request);
    }
}
