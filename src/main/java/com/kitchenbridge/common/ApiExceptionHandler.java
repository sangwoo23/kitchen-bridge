package com.kitchenbridge.common;

import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.time.Instant;
import java.util.List;

@RestControllerAdvice
public class ApiExceptionHandler {
    private final Messages messages;
    public ApiExceptionHandler(Messages messages) { this.messages = messages; }
    public record ErrorBody(Instant timestamp, int status, String message, List<String> details) {}
    private ResponseEntity<ErrorBody> error(HttpStatus status, String message, List<String> details) {
        return ResponseEntity.status(status).body(new ErrorBody(Instant.now(), status.value(), message, details));
    }
    @ExceptionHandler(AppException.class)
    ResponseEntity<ErrorBody> applicationError(AppException ex) {
        return error(ex.status(), messages.text(ex.getMessage(), ex.args()), List.of());
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorBody> invalid(MethodArgumentNotValidException ex) {
        var details = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage()).toList();
        return error(HttpStatus.BAD_REQUEST, messages.text("error.validation"), details);
    }
    @ExceptionHandler({ConstraintViolationException.class, HttpMessageNotReadableException.class})
    ResponseEntity<ErrorBody> malformed(Exception ex) {
        return error(HttpStatus.BAD_REQUEST, messages.text("error.malformed"), List.of());
    }
    @ExceptionHandler({org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
            org.springframework.web.bind.MissingServletRequestParameterException.class})
    ResponseEntity<ErrorBody> parameterError(Exception ex) {
        return error(HttpStatus.BAD_REQUEST, messages.text("error.validation"), List.of());
    }
    @ExceptionHandler({org.springframework.dao.DataAccessResourceFailureException.class,
            org.springframework.transaction.CannotCreateTransactionException.class})
    ResponseEntity<ErrorBody> unavailable(Exception ex) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, messages.text("error.retry"), List.of());
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ErrorBody> conflict(DataIntegrityViolationException ex) {
        return error(HttpStatus.CONFLICT, messages.text("error.dataConflict"), List.of());
    }
}
