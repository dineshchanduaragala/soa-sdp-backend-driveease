package com.klef.soa.sdp.exception;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(
        ResourceNotFoundException.class
    )
    public ResponseEntity<Map<String, Object>>
    handleResourceNotFoundException(
            ResourceNotFoundException ex) {

        Map<String, Object> response =
                new HashMap<>();

        response.put(
            "timestamp",
            LocalDateTime.now()
        );

        response.put(
            "status",
            HttpStatus.NOT_FOUND.value()
        );

        response.put(
            "message",
            ex.getMessage()
        );

        return new ResponseEntity<>(
            response,
            HttpStatus.NOT_FOUND
        );
    }

    @ExceptionHandler(
        UnauthorizedException.class
    )
    public ResponseEntity<Map<String, Object>>
    handleUnauthorizedException(
            UnauthorizedException ex) {

        Map<String, Object> response =
                new HashMap<>();

        response.put(
            "timestamp",
            LocalDateTime.now()
        );

        response.put(
            "status",
            HttpStatus.UNAUTHORIZED.value()
        );

        response.put(
            "message",
            ex.getMessage()
        );

        return new ResponseEntity<>(
            response,
            HttpStatus.UNAUTHORIZED
        );
    }

    @ExceptionHandler(DownstreamServiceException.class)
    public ResponseEntity<Map<String, Object>> handleDownstreamServiceException(
            DownstreamServiceException ex) {
        Map<String, Object> response = new HashMap<>();
        response.put("timestamp", LocalDateTime.now());
        response.put("status", HttpStatus.SERVICE_UNAVAILABLE.value());
        response.put("error", "Service Unavailable");
        response.put("message", ex.getMessage());
        return new ResponseEntity<>(response, HttpStatus.SERVICE_UNAVAILABLE);
    }

    @ExceptionHandler(
        MethodArgumentNotValidException.class
    )
    public ResponseEntity<Map<String, String>>
    handleValidationException(
            MethodArgumentNotValidException ex) {

        Map<String, String> errors =
                new HashMap<>();

        for (FieldError error :
                ex.getBindingResult()
                    .getFieldErrors()) {

            errors.put(
                error.getField(),
                error.getDefaultMessage()
            );
        }

        return new ResponseEntity<>(
            errors,
            HttpStatus.BAD_REQUEST
        );
    }

    @ExceptionHandler(
        org.springframework.security.access.AccessDeniedException.class
    )
    public ResponseEntity<Map<String, Object>>
    handleAccessDeniedException(
            org.springframework.security.access.AccessDeniedException ex) {

        Map<String, Object> response = new HashMap<>();
        response.put("timestamp", LocalDateTime.now());
        response.put("status", HttpStatus.FORBIDDEN.value());
        response.put("error", "Forbidden");
        response.put("message", "Access denied: insufficient permissions for this resource");

        return new ResponseEntity<>(response, HttpStatus.FORBIDDEN);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>>
    handleException(Exception ex) {

        Map<String, Object> response =
                new HashMap<>();

        response.put(
            "timestamp",
            LocalDateTime.now()
        );

        response.put(
            "status",
            HttpStatus.INTERNAL_SERVER_ERROR.value()
        );

        response.put(
            "message",
            ex.getMessage()
        );

        return new ResponseEntity<>(
            response,
            HttpStatus.INTERNAL_SERVER_ERROR
        );
    }
}