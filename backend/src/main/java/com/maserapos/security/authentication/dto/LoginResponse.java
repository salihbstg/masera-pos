package com.maserapos.security.authentication.dto;

public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresIn
) {
}
