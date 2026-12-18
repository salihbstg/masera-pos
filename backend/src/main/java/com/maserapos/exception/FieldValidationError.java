package com.maserapos.exception;

public record FieldValidationError(
        String field,
        String message
) {
}
