package com.garbigo.ai.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Map;

/** Every error leaves as a short, safe JSON message. Stack traces and internals never reach the app. */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Map<String, Object>> api(ApiException e) {
        return reply(e.status(), e.getMessage());
    }

    @ExceptionHandler(com.garbigo.ai.doc.DocumentException.class)
    ResponseEntity<Map<String, Object>> document(com.garbigo.ai.doc.DocumentException e) {
        return reply(e.status(), e.getMessage());
    }

    @ExceptionHandler(com.garbigo.ai.mail.EmailException.class)
    ResponseEntity<Map<String, Object>> email(com.garbigo.ai.mail.EmailException e) {
        return reply(e.status(), e.getMessage());
    }

    @ExceptionHandler(LimitExceededException.class)
    ResponseEntity<Map<String, Object>> limited(LimitExceededException e) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.retryAfterSeconds()))
                .body(Map.of("error", "too_many_requests", "message", e.getMessage(),
                        "retryAfterSeconds", e.retryAfterSeconds()));
    }

    @ExceptionHandler(LlmException.class)
    ResponseEntity<Map<String, Object>> llm(LlmException e) {
        boolean busy = e.status() == 503 || e.status() == 429 || e.status() == 529;
        return reply(busy ? 503 : 502, e.getMessage());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class,
            jakarta.validation.ConstraintViolationException.class})
    ResponseEntity<Map<String, Object>> invalid(Exception e) {
        return reply(400, "Please check what you sent and try again.");
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<Map<String, Object>> denied(AccessDeniedException e) {
        return reply(403, "Your role cannot do that.");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<Map<String, Object>> missing(NoResourceFoundException e) {
        return reply(404, "There is nothing at this address.");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<Map<String, Object>> wrongMethod(HttpRequestMethodNotSupportedException e) {
        return reply(405, "This address does not accept that kind of request.");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, Object>> unexpected(Exception e) {
        log.error("Unexpected error", e);
        return reply(500, "Something went wrong on our side. Please try again.");
    }

    private static ResponseEntity<Map<String, Object>> reply(int status, String message) {
        return ResponseEntity.status(status).body(Map.of("error", HttpStatus.valueOf(status).name().toLowerCase(),
                "message", message));
    }
}
