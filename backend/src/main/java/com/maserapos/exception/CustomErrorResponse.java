package com.maserapos.exception;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CustomErrorResponse(
        String message,
        Instant timestamp,
        int status,
        String error,
        String path,
        List<FieldValidationError> validationErrors
) {
}
