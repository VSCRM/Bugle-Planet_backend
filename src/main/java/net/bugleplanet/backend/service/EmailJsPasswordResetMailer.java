package net.bugleplanet.backend.service;

import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;

// Delivery over HTTPS through the EmailJS REST API (MAIL_PROVIDER=emailjs). Hosts such as Render free block every
// SMTP port, but plain HTTPS (443) always works. The letter itself is the EmailJS template. It receives
// to_email, to_name, reset_code (the name the frontend's template uses), passcode and time.
@Log4j2
@Component
@ConditionalOnExpression("'${app.mail.enabled:false}' == 'true' and '${app.mail.provider:smtp}' == 'emailjs'")
public class EmailJsPasswordResetMailer implements PasswordResetMailer {
    static final String API_URL = "https://api.emailjs.com/api/v1.0/email/send";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.of("Europe/Kyiv"));
    private final RestClient client;
    private final String serviceId;
    private final String templateId;
    private final String publicKey;
    private final String privateKey;

    @Autowired
    public EmailJsPasswordResetMailer(@Value("${app.mail.emailjs.service-id:}") String serviceId,
                                      @Value("${app.mail.emailjs.template-id:}") String templateId,
                                      @Value("${app.mail.emailjs.public-key:}") String publicKey,
                                      @Value("${app.mail.emailjs.private-key:}") String privateKey) {
        this(RestClient.builder().requestFactory(withTimeouts()), serviceId, templateId, publicKey, privateKey);
    }

    // The builder is taken as is, so a test can bind a mock server to it
    EmailJsPasswordResetMailer(RestClient.Builder builder, String serviceId, String templateId, String publicKey,
                               String privateKey) {
        if (isBlank(serviceId) || isBlank(templateId) || isBlank(publicKey) || isBlank(privateKey))
            throw new IllegalStateException("MAIL_PROVIDER=emailjs needs EMAILJS_SERVICE_ID, EMAILJS_TEMPLATE_ID, "
                    + "EMAILJS_PUBLIC_KEY and EMAILJS_PRIVATE_KEY");
        this.client = builder.baseUrl(API_URL).build();
        this.serviceId = serviceId.trim();
        this.templateId = templateId.trim();
        this.publicKey = publicKey.trim();
        this.privateKey = privateKey.trim();
    }

    private static SimpleClientHttpRequestFactory withTimeouts() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(10_000);
        return factory;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    // Async: the HTTP call must not hold the request thread and its DB connection
    @Async
    @Override
    public void sendCode(String email, String code) {
        Map<String, Object> body = Map.of(
                "service_id", serviceId,
                "template_id", templateId,
                "user_id", publicKey,
                "accessToken", privateKey,
                "template_params", Map.of(
                        "to_email", email,
                        "to_name", email,
                        "reset_code", code,
                        "passcode", code,
                        "time", TIME.format(Instant.now().plus(CODE_TTL))));
        try {
            client.post().body(body).retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            // Swallowed on purpose: an error here must not reveal that the account exists
            log.error("Could not send the recovery email through EmailJS", e);
        }
    }
}
