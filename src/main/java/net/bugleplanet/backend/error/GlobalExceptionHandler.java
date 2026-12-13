package net.bugleplanet.backend.error;

import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.Map;

// Every error is an RFC 9457 problem (application/problem+json) with an extra machine-readable "code"
@Log4j2
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    @ExceptionHandler(ApiException.class)
    ResponseEntity<ProblemDetail> handleApiException(ApiException ex) {
        ErrorCode code = ex.getCode();
        ProblemDetail problem = problem(code, ex.getMessage());
        ResponseEntity.BodyBuilder response = ResponseEntity.status(code.status());

        if (ex.getRetryAfterMinutes() != null) {
            problem.setProperty("retryAfterMinutes", ex.getRetryAfterMinutes());
            response.header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterMinutes() * 60L));
        }
        return response.body(problem);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error -> fieldErrors.putIfAbsent(error.getField(),
                error.getDefaultMessage()));
        ProblemDetail problem = problem(ErrorCode.INVALID_INPUT, "Request validation failed");
        problem.setTitle("Validation failed");
        problem.setProperty("fieldErrors", fieldErrors);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    // Errors raised by Spring itself (malformed JSON, wrong method, unknown URL) get a code too
    @Override
    protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers, HttpStatusCode statusCode,
                                                          WebRequest request) {
        if (body instanceof ProblemDetail problem && (problem.getProperties() == null || !problem.getProperties().containsKey("code")))
            problem.setProperty("code", genericCode(statusCode).value());
        return super.createResponseEntity(body, headers, statusCode, request);
    }

    // Security exceptions must reach Spring Security's own handlers (JSON 401/403), not become a 500
    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
    void rethrowSecurityExceptions(Exception ex) throws Exception {
        throw ex;
    }

    // The message of an unexpected exception is only logged, never sent to the client
    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> handleUnexpected(Exception ex) {
        log.error("Unhandled exception", ex);
        return ResponseEntity.status(ErrorCode.INTERNAL_ERROR.status())
                .body(problem(ErrorCode.INTERNAL_ERROR, "Unexpected server error"));
    }

    private static ProblemDetail problem(ErrorCode code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), detail);
        problem.setTitle(code.status().getReasonPhrase());
        problem.setProperty("code", code.value());
        return problem;
    }

    private static ErrorCode genericCode(HttpStatusCode status) {
        return switch (status.value()) {
            case 401 -> ErrorCode.UNAUTHORIZED;
            case 403 -> ErrorCode.FORBIDDEN;
            case 404 -> ErrorCode.NOT_FOUND;
            // The upload limit of the server (spring.servlet.multipart.max-file-size)
            case 413 -> ErrorCode.IMAGE_SIZE;
            default -> status.is5xxServerError() ? ErrorCode.INTERNAL_ERROR: ErrorCode.INVALID_INPUT;
        };
    }
}
