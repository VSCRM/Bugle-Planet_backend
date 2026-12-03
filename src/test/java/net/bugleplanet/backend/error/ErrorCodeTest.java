package net.bugleplanet.backend.error;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class ErrorCodeTest {
    // Codes the frontend understands (services/apiError.ts and i18n "auth.*")
    private static final Set<String> FRONTEND_CODES = Set.of("invalid_input", "unauthorized", "forbidden",
            "not_found", "internal_error", "email_taken", "invalid_credentials", "account_disabled",
            "wrong_password", "weak_password", "user_not_found", "rate_limit", "invalid_code", "code_expired",
            "code_not_found", "cannot_modify_self", "last_admin", "article_not_found", "rights_required",
            "image_type", "image_size");

    @Test
    void everyCodeTheFrontendKnowsExists() {
        Set<String> backend = Arrays.stream(ErrorCode.values()).map(ErrorCode::value).collect(Collectors.toSet());

        assertThat(backend).containsAll(FRONTEND_CODES);
    }

    @Test
    void valuesAreLowerSnakeCase() {
        for (ErrorCode code : ErrorCode.values())
            assertThat(code.value()).matches("[a-z]+(_[a-z]+)*");
    }

    @Test
    void wrongPasswordIsNot401BecauseTheFrontendSignsOutOn401() {
        assertThat(ErrorCode.WRONG_PASSWORD.status().value()).isEqualTo(400);
    }
}
