package net.bugleplanet.backend.error;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import net.bugleplanet.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
@Import({TestcontainersConfiguration.class, GlobalExceptionHandlerTest.ThrowingController.class})
class GlobalExceptionHandlerTest {
    @Autowired
    private MockMvc mockMvc;

    @RestController
    @RequestMapping("/api/test-errors")
    public static class ThrowingController {
        public record Body(@NotBlank(message = "Email is required") String email) {}

        @GetMapping("/conflict")
        public void conflict() {
            throw new ApiException(ErrorCode.EMAIL_TAKEN, "This email is already registered");
        }

        @GetMapping("/rate-limit")
        public void rateLimit() {
            throw new ApiException(ErrorCode.RATE_LIMIT, "Too many attempts", 7);
        }

        @GetMapping("/unexpected")
        public void unexpected() {
            throw new IllegalStateException("secret internal detail");
        }

        @PostMapping("/validate")
        public void validate(@Valid @RequestBody Body body) {
        }
    }

    @Test
    void apiExceptionBecomesAProblemWithItsCode() throws Exception {
        mockMvc.perform(get("/api/test-errors/conflict"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").value("Conflict"))
                .andExpect(jsonPath("$.code").value("email_taken"))
                .andExpect(jsonPath("$.detail").value("This email is already registered"));
    }

    @Test
    void rateLimitTellsHowLongToWait() throws Exception {
        mockMvc.perform(get("/api/test-errors/rate-limit"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "420"))
                .andExpect(jsonPath("$.code").value("rate_limit"))
                .andExpect(jsonPath("$.retryAfterMinutes").value(7));
    }

    @Test
    void validationErrorListsTheFields() throws Exception {
        mockMvc.perform(post("/api/test-errors/validate").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_input"))
                .andExpect(jsonPath("$.fieldErrors.email").value("Email is required"));
    }

    @Test
    void malformedJsonIsInvalidInput() throws Exception {
        mockMvc.perform(post("/api/test-errors/validate").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_input"));
    }

    @Test
    void errorsRaisedBySpringHaveACodeToo() throws Exception {
        mockMvc.perform(delete("/api/test-errors/validate"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").exists());
    }

    @Test
    void unexpectedExceptionDoesNotLeakItsMessage() throws Exception {
        mockMvc.perform(get("/api/test-errors/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("internal_error"))
                .andExpect(content().string(not(containsString("secret internal detail"))));
    }
}
