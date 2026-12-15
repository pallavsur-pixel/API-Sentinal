package com.apisentinel.common;

import java.time.Instant;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(ApiException.class)
    ResponseEntity<?> api(ApiException ex) { return response(ex.getStatus(), ex.getMessage()); }
    @ExceptionHandler(BadCredentialsException.class)
    ResponseEntity<?> credentials() { return response(401, "Invalid email or password."); }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<?> invalid(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream().map(e -> e.getField() + ": " + e.getDefaultMessage()).distinct().collect(Collectors.joining("; "));
        return response(400, message.isBlank() ? "Request validation failed." : message);
    }
    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    ResponseEntity<?> conflict() { return response(409, "The request conflicts with existing data."); }
    @ExceptionHandler(Exception.class)
    ResponseEntity<?> unexpected() { return response(500, "An unexpected error occurred."); }
    private ResponseEntity<Map<String, Object>> response(int status, String message) {
        return ResponseEntity.status(status).body(Map.of("timestamp", Instant.now(), "status", status, "error", HttpStatus.valueOf(status).getReasonPhrase(), "message", message));
    }
}
