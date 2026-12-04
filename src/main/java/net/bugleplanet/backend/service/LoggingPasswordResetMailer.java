package net.bugleplanet.backend.service;

import lombok.extern.log4j.Log4j2;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

// Development only: puts the code into the log instead of an email. Never enable in production.
@Log4j2
@Component
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingPasswordResetMailer implements PasswordResetMailer {
    @Override
    public void sendCode(String email, String code) {
        log.warn("MAIL DISABLED: recovery code for {} is {}", email, code);
    }
}
