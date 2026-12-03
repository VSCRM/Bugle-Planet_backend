package net.bugleplanet.backend.error;

import org.springframework.http.HttpStatus;

import java.util.Locale;

// Every error the API can answer, with its HTTP status. The frontend translates errors by value(), not by text.
public enum ErrorCode {
    // Generic, also used for framework errors
    INVALID_INPUT(HttpStatus.BAD_REQUEST),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED),
    FORBIDDEN(HttpStatus.FORBIDDEN),
    NOT_FOUND(HttpStatus.NOT_FOUND),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR),

    // Accounts
    EMAIL_TAKEN(HttpStatus.CONFLICT),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED),
    ACCOUNT_DISABLED(HttpStatus.FORBIDDEN),

    // 400, not 401: the frontend signs the user out on any 401 that carried a token
    WRONG_PASSWORD(HttpStatus.BAD_REQUEST),
    WEAK_PASSWORD(HttpStatus.BAD_REQUEST),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND),
    RATE_LIMIT(HttpStatus.TOO_MANY_REQUESTS),

    // Password recovery
    INVALID_CODE(HttpStatus.BAD_REQUEST),
    CODE_EXPIRED(HttpStatus.BAD_REQUEST),
    CODE_NOT_FOUND(HttpStatus.BAD_REQUEST),

    // Administration
    CANNOT_MODIFY_SELF(HttpStatus.BAD_REQUEST),
    LAST_ADMIN(HttpStatus.BAD_REQUEST),

    // News and pictures
    ARTICLE_NOT_FOUND(HttpStatus.NOT_FOUND),
    RIGHTS_REQUIRED(HttpStatus.BAD_REQUEST),
    IMAGE_TYPE(HttpStatus.BAD_REQUEST),
    IMAGE_SIZE(HttpStatus.valueOf(413));

    private final HttpStatus status;

    ErrorCode(HttpStatus status) {
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }

    // "EMAIL_TAKEN" -> "email_taken"
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }
}
