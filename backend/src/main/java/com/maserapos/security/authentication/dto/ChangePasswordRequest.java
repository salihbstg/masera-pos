package com.maserapos.security.authentication.dto;

import com.maserapos.validation.MaxUtf8Bytes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "Mevcut şifre boş olamaz.")
        @MaxUtf8Bytes(value = 72, message = "Şifre en fazla 72 byte (UTF-8) olabilir.")
        String currentPassword,
        @NotBlank(message = "Yeni şifre boş olamaz.")
        @Size(min = 8, max = 72, message = "Şifre 8-72 karakter arasında olmalıdır.")
        @MaxUtf8Bytes(value = 72, message = "Şifre en fazla 72 byte (UTF-8) olabilir.")
        String newPassword
) {
}
