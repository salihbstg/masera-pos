package com.maserapos.role.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateRoleRequest(
        @NotNull(message = "Şirket boş olamaz.")
        UUID companyUuid,
        @NotBlank(message = "Rol adı boş olamaz.")
        @Size(min = 2, max = 50, message = "Rol adı 2-50 karakter arasında olmalıdır.")
        String name
) {
}
