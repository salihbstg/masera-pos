package com.maserapos.exception;

import java.time.Instant;

public record CustomErrorResponse(
        String message,
        Instant timestamp,
        int status
) {
}
