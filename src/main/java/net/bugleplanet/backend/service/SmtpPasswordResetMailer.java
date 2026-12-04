package net.bugleplanet.backend.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Log4j2
@Component
@ConditionalOnExpression("'${app.mail.enabled:false}' == 'true' and '${app.mail.provider:smtp}' == 'smtp'")
public class SmtpPasswordResetMailer implements PasswordResetMailer {
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.of("Europe/Kyiv"));
    private final JavaMailSender mailSender;
    private final String from;
    private final String htmlTemplate;

    // The template is read once at startup, so a missing file fails fast instead of on the first email
    public SmtpPasswordResetMailer(JavaMailSender mailSender, @Value("${app.mail.from}") String from)
            throws IOException {
        this.mailSender = mailSender;
        this.from = from;
        this.htmlTemplate =
                new ClassPathResource("mail/password-reset.html").getContentAsString(StandardCharsets.UTF_8);
    }

    // Async: an unreachable SMTP server must not hold the request thread and its DB connection
    @Async
    @Override
    public void sendCode(String email, String code) {
        // The code is digits only and the time is generated here, so no HTML escaping is needed
        String until = TIME.format(Instant.now().plus(CODE_TTL));
        String html = htmlTemplate.replace("{{passcode}}", code).replace("{{time}}", until);
        String plain = "Щоб підтвердити відновлення пароля, використайте одноразовий код: " + code + "\n"
                + "Код дійсний протягом " + CODE_TTL.toMinutes() + " хвилин, до " + until + ".\n\n"
                + "Нікому не повідомляйте цей код. Якщо ви не робили цього запиту, просто ігноруйте цей лист.";
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(new InternetAddress(from, "Bugle Planet", "UTF-8"));
            helper.setTo(email);
            helper.setSubject("Bugle Planet: код відновлення пароля");
            helper.setText(plain, html);
            mailSender.send(message);
        } catch (MailException | MessagingException | UnsupportedEncodingException e) {
            // Swallowed on purpose: an error here must not reveal that the account exists
            log.error("Could not send the recovery email", e);
        }
    }
}
