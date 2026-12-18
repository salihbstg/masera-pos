package com.maserapos.company.dto;

import com.maserapos.validation.MaxUtf8Bytes;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateCompanyRequest(
        @NotBlank(message = "Şirket adı boş olamaz.")
        @Size(min = 3, max = 50, message = "Şirket adı 3-50 karakter arasında olmalıdır.")
        String companyName,
        @NotBlank(message = "İletişim emaili boş olamaz.")
        @Email(message = "Geçersiz email formatı.")
        @Size(max = 50, message = "Email en fazla 50 karakter olabilir.")
        String contactEmail,
        @NotBlank(message = "Şifre boş olamaz.")
        @Size(min = 8, max = 72, message = "Şifre 8-72 karakter arasında olmalıdır.")
        @MaxUtf8Bytes(value = 72, message = "Şifre en fazla 72 byte (UTF-8) olabilir.")
        String password,
        @Pattern(regexp = "^\\+?[0-9]{10,12}$", message = "Geçersiz telefon formatı.")
        String phone
) {
}
