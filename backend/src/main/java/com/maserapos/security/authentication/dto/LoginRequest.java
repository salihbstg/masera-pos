package com.maserapos.security.authentication.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

public record LoginRequest(
        UUID portalAddress,
        @NotBlank(message = "Kullanıcı bilgileri boş olamaz.")
        String identifier,
        @NotBlank(message = "Kullanıcı bilgileri boş olamaz.")
        String password
) {
}
