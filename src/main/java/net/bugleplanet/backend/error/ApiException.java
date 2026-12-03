package net.bugleplanet.backend.error;

import lombok.Getter;

// The one exception services throw for an expected failure; GlobalExceptionHandler turns it into a problem response
@Getter
public class ApiException extends RuntimeException {
    private final ErrorCode code;
    // Only for RATE_LIMIT: how long the client has to wait
    private final Integer retryAfterMinutes;

    public ApiException(ErrorCode code, String message) {
        this(code, message, null);
    }

    public ApiException(ErrorCode code, String message, Integer retryAfterMinutes) {
        super(message);
        this.code = code;
        this.retryAfterMinutes = retryAfterMinutes;
    }
}
