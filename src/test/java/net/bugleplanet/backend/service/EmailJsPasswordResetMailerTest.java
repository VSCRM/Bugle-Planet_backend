package net.bugleplanet.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class EmailJsPasswordResetMailerTest {
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

    private EmailJsPasswordResetMailer mailer() {
        return new EmailJsPasswordResetMailer(builder, "svc", "tpl", "pub", "priv");
    }

    @Test
    void postsTheCodeAndTheKeysToTheEmailJsApi() {
        server.expect(requestTo(EmailJsPasswordResetMailer.API_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.service_id").value("svc"))
                .andExpect(jsonPath("$.template_id").value("tpl"))
                .andExpect(jsonPath("$.user_id").value("pub"))
                .andExpect(jsonPath("$.accessToken").value("priv"))
                .andExpect(jsonPath("$.template_params.to_email").value("reader@example.test"))
                .andExpect(jsonPath("$.template_params.reset_code").value("123456"))
                .andExpect(jsonPath("$.template_params.passcode").value("123456"))
                .andExpect(jsonPath("$.template_params.time").exists())
                .andRespond(withSuccess());

        mailer().sendCode("reader@example.test", "123456");

        server.verify();
    }

    @Test
    void aProviderErrorIsSwallowedSoItNeverRevealsTheAccount() {
        server.expect(requestTo(EmailJsPasswordResetMailer.API_URL)).andRespond(withServerError());

        assertThatCode(() -> mailer().sendCode("reader@example.test", "123456")).doesNotThrowAnyException();
    }

    @Test
    void refusesToStartWithoutAllTheKeys() {
        assertThatThrownBy(() -> new EmailJsPasswordResetMailer(RestClient.builder(), "svc", "tpl", "pub", " "))
                .isInstanceOf(IllegalStateException.class);
    }
}
