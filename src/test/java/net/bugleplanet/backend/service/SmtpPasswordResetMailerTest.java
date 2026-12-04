package net.bugleplanet.backend.service;

import jakarta.mail.BodyPart;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SmtpPasswordResetMailerTest {
    private final JavaMailSender sender = mock(JavaMailSender.class);

    private SmtpPasswordResetMailer mailer() throws IOException {
        when(sender.createMimeMessage()).thenReturn(new MimeMessage((Session) null));
        return new SmtpPasswordResetMailer(sender, "no-reply@bugleplanet.test");
    }

    // All text of a message, including both alternatives of a multipart one
    private static String text(Part part) throws MessagingException, IOException {
        Object content = part.getContent();
        if (content instanceof Multipart multipart) {
            StringBuilder all = new StringBuilder();
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart child = multipart.getBodyPart(i);
                all.append(text(child)).append('\n');
            }
            return all.toString();
        }
        return String.valueOf(content);
    }

    @Test
    void sendsAnHtmlAndAPlainTextVersionWithTheCode() throws Exception {
        mailer().sendCode("reader@example.test", "123456");

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(sender).send(captor.capture());
        MimeMessage message = captor.getValue();

        assertThat(message.getSubject()).contains("Bugle Planet");
        assertThat(message.getAllRecipients()[0]).hasToString("reader@example.test");
        assertThat(((InternetAddress) message.getFrom()[0]).getAddress()).isEqualTo("no-reply@bugleplanet.test");
        String body = text(message);
        assertThat(body).contains("123456").contains("<strong").contains("15");
        assertThat(body).doesNotContain("{{passcode}}").doesNotContain("{{time}}");
    }

    @Test
    void aMailErrorIsSwallowedSoItNeverRevealsTheAccount() throws Exception {
        SmtpPasswordResetMailer mailer = mailer();
        doThrow(new MailSendException("smtp down")).when(sender).send(any(MimeMessage.class));

        assertThatCode(() -> mailer.sendCode("reader@example.test", "123456")).doesNotThrowAnyException();
    }
}
