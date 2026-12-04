package net.bugleplanet.backend.service;

import java.time.Duration;

public interface PasswordResetMailer {
    // Single source of truth: the service stores this expiry and the email prints it
    Duration CODE_TTL = Duration.ofMinutes(15);

    void sendCode(String email, String code);
}
