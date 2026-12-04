package net.bugleplanet.backend.web;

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

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class PasswordRecoveryController {
    private final PasswordRecoveryService recovery;

    @PostMapping("/forgot-password")
    public ForgotPasswordResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return recovery.request(request.email());
    }

    @PostMapping("/reset-password")
    public AuthResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return recovery.reset(request);
    }
}
