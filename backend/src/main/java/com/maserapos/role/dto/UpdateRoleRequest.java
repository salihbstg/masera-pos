package com.maserapos.role.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateRoleRequest(
        @NotBlank(message = "Rol adı boş olamaz.")
        @Size(min = 2, max = 50, message = "Rol adı 2-50 karakter arasında olmalıdır.")
        String name
) {
}
