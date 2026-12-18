package com.maserapos.permission.dto;

import jakarta.validation.constraints.NotNull;

import java.util.Set;

/** Kullanıcıya özel izinlerin tamamı: listelerde olmayan özel izinler kaldırılır (rol izinleri etkilenmez). */
public record UserPermissionsRequest(
        @NotNull(message = "Verilen izin listesi boş olamaz.")
        Set<@NotNull(message = "İzin kodu boş olamaz.") String> grants,
        @NotNull(message = "Reddedilen izin listesi boş olamaz.")
        Set<@NotNull(message = "İzin kodu boş olamaz.") String> denies
) {
}
