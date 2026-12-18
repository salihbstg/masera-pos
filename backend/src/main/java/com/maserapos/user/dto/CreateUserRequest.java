package com.maserapos.user.dto;

import com.maserapos.validation.MaxUtf8Bytes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateUserRequest(
        @NotBlank(message = "Kullanıcı adı boş olamaz.")
        @Size(min = 3, max = 50, message = "Kullanıcı adı 3-50 karakter arasında olmalıdır.")
        String username,
        @NotBlank(message = "Şifre boş olamaz.")
        @Size(min = 8, max = 72, message = "Şifre 8-72 karakter arasında olmalıdır.")
        @MaxUtf8Bytes(value = 72, message = "Şifre en fazla 72 byte (UTF-8) olabilir.")
        String password,
        @NotNull(message = "Rol boş olamaz.")
        UUID roleUuid
) {
}
