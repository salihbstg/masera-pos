package com.maserapos.exception;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@ControllerAdvice
public class GlobalExceptionHandler {

    private ResponseEntity<CustomErrorResponse> generateCustomErrorResponse(String message, int status) {
        return ResponseEntity.status(status).body(
                new CustomErrorResponse(
                        message,
                        Instant.now(),
                        status
                )
        );
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<CustomErrorResponse> handleResponseStatusException(
            ResponseStatusException ex
    ) {
        return generateCustomErrorResponse(ex.getReason(),ex.getStatusCode().value());
    }
}
